#!/usr/bin/env python3
"""Treina o detector de placas (YOLOX, uma classe) a partir dos manifestos gerados por fetch_openimages.py.

Exemplos:
  # Colab / GPU
  python scripts/train.py --data data/openimages --variant nano --size 640 --epochs 150 --batch 32 --out runs/nano640
  # teste rápido na CPU
  python scripts/train.py --data data/smoke --train-split validation --val-split test --epochs 2 --batch 4 --size 320 --out runs/smoke

Salva em --out: last.pt, best.pt (maior taxa de placas cobertas na validação), config.json, history.jsonl.
"""

from __future__ import annotations

import argparse
import copy
import json
import math
import random
import sys
import time
from pathlib import Path

import numpy as np
import torch
import torch.nn as nn
from torch.utils.data import DataLoader

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from plateoff_ml.data import PlateDataset  # noqa: E402
from plateoff_ml.metrics import Accumulator, postprocess  # noqa: E402
from plateoff_ml.model import AppExportWrapper, build_model  # noqa: E402


class ModelEMA:
    """Média exponencial dos pesos (como no YOLOX); é ela que vai para avaliação e exportação."""

    def __init__(self, model: nn.Module, decay: float = 0.9998):
        self.ema = copy.deepcopy(model).eval()
        self.updates = 0
        self.decay = lambda x: decay * (1 - math.exp(-x / 2000))
        for p in self.ema.parameters():
            p.requires_grad_(False)

    @torch.no_grad()
    def update(self, model: nn.Module):
        self.updates += 1
        d = self.decay(self.updates)
        msd = model.state_dict()
        for k, v in self.ema.state_dict().items():
            if v.dtype.is_floating_point:
                v.mul_(d).add_(msd[k].detach(), alpha=1 - d)


def build_optimizer(model: nn.Module, kind: str, lr: float, weight_decay: float):
    decay, no_decay = [], []
    for name, p in model.named_parameters():
        if not p.requires_grad:
            continue
        (no_decay if p.ndim <= 1 or name.endswith(".bias") else decay).append(p)
    groups = [{"params": decay, "weight_decay": weight_decay}, {"params": no_decay, "weight_decay": 0.0}]
    if kind == "adamw":
        return torch.optim.AdamW(groups, lr=lr, betas=(0.9, 0.999))
    return torch.optim.SGD(groups, lr=lr, momentum=0.9, nesterov=True)


def lr_at(it: int, total: int, warmup: int, base: float, min_ratio: float = 0.05) -> float:
    if it < warmup:
        return base * (it / max(1, warmup)) ** 2
    progress = (it - warmup) / max(1, total - warmup)
    return base * (min_ratio + (1 - min_ratio) * 0.5 * (1 + math.cos(math.pi * progress)))


@torch.no_grad()
def evaluate(model: nn.Module, dataset: PlateDataset, size: int, device: torch.device, conf: float, iou: float,
             batch: int) -> dict:
    wrapper = AppExportWrapper(model, size).to(device).eval()
    acc = Accumulator()
    loader = DataLoader(dataset, batch_size=batch, shuffle=False, num_workers=2)
    for imgs, _, idxs in loader:
        out = wrapper(imgs.to(device).permute(0, 2, 3, 1)).float().cpu().numpy()
        for raw, idx in zip(out, idxs.tolist()):
            item = dataset.items[idx]
            w, h = item["width"], item["height"]
            scale = min(size / w, size / h)
            pad_x = float(int((size - int(w * scale + 0.5)) / 2))
            pad_y = float(int((size - int(h * scale + 0.5)) / 2))
            boxes, _ = postprocess(raw, conf, iou, scale, pad_x, pad_y, w, h)
            gt = np.array(item["boxes"], dtype=np.float32).reshape(-1, 4)
            acc.add(gt, boxes, w)
    model.head.decode_in_inference = True
    return acc.summary()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--data", type=Path, required=True)
    ap.add_argument("--train-split", default="train")
    ap.add_argument("--val-split", default="validation")
    ap.add_argument("--variant", default="nano", choices=["nano", "tiny", "s"])
    ap.add_argument("--size", type=int, default=640)
    ap.add_argument("--epochs", type=int, default=150)
    ap.add_argument("--no-aug-epochs", type=int, default=15, help="últimas épocas sem mosaic e com perda L1")
    ap.add_argument("--batch", type=int, default=32)
    ap.add_argument("--optimizer", default="sgd", choices=["sgd", "adamw"],
                    help="sgd = receita YOLOX; adamw converge mais rápido do zero (lr ~0.002, weight-decay ~0.05)")
    ap.add_argument("--lr", type=float, default=0.01, help="lr base para batch 64 (escala linear)")
    ap.add_argument("--weight-decay", type=float, default=5e-4)
    ap.add_argument("--warmup-epochs", type=int, default=5)
    ap.add_argument("--workers", type=int, default=4)
    ap.add_argument("--eval-every", type=int, default=5)
    ap.add_argument("--conf", type=float, default=0.25, help="threshold usado na validação durante o treino")
    ap.add_argument("--nms", type=float, default=0.45)
    ap.add_argument("--init", type=Path, default=None,
                    help="checkpoint para iniciar (ex.: run anterior). Pesos COCO do YOLOX: ver ml/README.md (licença)")
    ap.add_argument("--resume", action="store_true", help="continua de --out/last.pt")
    ap.add_argument("--device", default="cuda" if torch.cuda.is_available() else "cpu")
    ap.add_argument("--seed", type=int, default=0)
    ap.add_argument("--out", type=Path, required=True)
    args = ap.parse_args()

    random.seed(args.seed)
    np.random.seed(args.seed)
    torch.manual_seed(args.seed)
    device = torch.device(args.device)
    args.out.mkdir(parents=True, exist_ok=True)

    train_set = PlateDataset(args.data / f"{args.train_split}.jsonl", args.size, train=True)
    val_set = PlateDataset(args.data / f"{args.val_split}.jsonl", args.size, train=False)
    loader = DataLoader(train_set, batch_size=args.batch, shuffle=True, num_workers=args.workers, drop_last=True,
                        pin_memory=device.type == "cuda", persistent_workers=args.workers > 0)

    model = build_model(args.variant).to(device)
    if args.init:
        state = torch.load(args.init, map_location="cpu", weights_only=False)
        state = state.get("ema") or state.get("model") or state
        own = model.state_dict()
        loaded = {k: v for k, v in state.items() if k in own and own[k].shape == v.shape}
        model.load_state_dict(loaded, strict=False)
        print(f"init: {len(loaded)}/{len(own)} tensores carregados de {args.init}")

    base_lr = args.lr * args.batch / 64
    optimizer = build_optimizer(model, args.optimizer, base_lr, args.weight_decay)
    ema = ModelEMA(model)
    use_amp = device.type == "cuda"
    scaler = torch.amp.GradScaler("cuda", enabled=use_amp)

    config = {k: (str(v) if isinstance(v, Path) else v) for k, v in vars(args).items()}
    config.update({"num_classes": 1, "input": "RGB 0-255 letterbox pad 114", "train_images": len(train_set),
                   "val_images": len(val_set)})
    manifest = args.data / "MANIFEST.json"
    if manifest.exists():
        config["data_manifest"] = json.loads(manifest.read_text())
    (args.out / "config.json").write_text(json.dumps(config, indent=2))

    start_epoch, best = 0, -1.0
    if args.resume and (args.out / "last.pt").exists():
        ckpt = torch.load(args.out / "last.pt", map_location="cpu", weights_only=False)
        model.load_state_dict(ckpt["model"])
        ema.ema.load_state_dict(ckpt["ema"])
        ema.updates = ckpt["ema_updates"]
        optimizer.load_state_dict(ckpt["optimizer"])
        start_epoch, best = ckpt["epoch"] + 1, ckpt.get("best", -1.0)
        print(f"retomando da época {start_epoch}")

    iters_per_epoch = len(loader)
    total_iters = iters_per_epoch * args.epochs
    warmup_iters = iters_per_epoch * args.warmup_epochs
    history = (args.out / "history.jsonl").open("a")

    for epoch in range(start_epoch, args.epochs):
        last_phase = epoch >= args.epochs - args.no_aug_epochs
        train_set.mosaic_prob = 0.0 if last_phase else 0.5
        model.head.use_l1 = last_phase
        model.train()
        t0 = time.time()
        sums: dict[str, float] = {}
        for i, (imgs, targets, _) in enumerate(loader):
            it = epoch * iters_per_epoch + i
            for g in optimizer.param_groups:
                g["lr"] = lr_at(it, total_iters, warmup_iters, base_lr)
            imgs, targets = imgs.to(device, non_blocking=True), targets.to(device, non_blocking=True)
            with torch.autocast(device_type=device.type, enabled=use_amp):
                losses = model(imgs, targets)
            optimizer.zero_grad(set_to_none=True)
            scaler.scale(losses["total_loss"]).backward()
            scaler.step(optimizer)
            scaler.update()
            ema.update(model)
            for k, v in losses.items():
                sums[k] = sums.get(k, 0.0) + float(v.detach() if torch.is_tensor(v) else v)
        record = {"epoch": epoch, "lr": optimizer.param_groups[0]["lr"], "seconds": round(time.time() - t0, 1),
                  **{k: round(v / max(1, iters_per_epoch), 4) for k, v in sums.items()}}

        is_last = epoch == args.epochs - 1
        if (epoch + 1) % args.eval_every == 0 or is_last:
            metrics = evaluate(ema.ema, val_set, args.size, device, args.conf, args.nms, args.batch)
            record["val"] = metrics
            score = metrics["plate_coverage_rate"] or 0.0
            if score > best:
                best = score
                torch.save({"model": model.state_dict(), "ema": ema.ema.state_dict(), "config": config,
                            "epoch": epoch, "val": metrics}, args.out / "best.pt")
        torch.save({"model": model.state_dict(), "ema": ema.ema.state_dict(), "ema_updates": ema.updates,
                    "optimizer": optimizer.state_dict(), "config": config, "epoch": epoch, "best": best},
                   args.out / "last.pt")
        history.write(json.dumps(record) + "\n")
        history.flush()
        print(json.dumps(record))
    history.close()
    print(f"melhor taxa de placas cobertas na validação: {best:.4f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
