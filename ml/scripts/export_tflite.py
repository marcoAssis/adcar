#!/usr/bin/env python3
"""Exporta um checkpoint para .tflite (LiteRT) no contrato do app e confere a paridade numérica com o PyTorch.

  python scripts/export_tflite.py --ckpt runs/nano640/best.pt --out export/plate_detector

Gera:
  <out>.tflite                    float32
  <out>.json                      metadados: contrato de entrada/saída, sha256, thresholds, origem dos dados
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from pathlib import Path

import numpy as np
import torch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from plateoff_ml.model import PAD_VALUE, AppExportWrapper, load_checkpoint  # noqa: E402


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--ckpt", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True, help="caminho sem extensão")
    ap.add_argument("--size", type=int, default=None, help="padrão: tamanho do treino")
    ap.add_argument("--conf", type=float, default=0.35, help="threshold recomendado (ajuste com eval_tflite.py)")
    ap.add_argument("--nms", type=float, default=0.45)
    args = ap.parse_args()

    import litert_torch
    from ai_edge_litert.interpreter import Interpreter

    model, cfg = load_checkpoint(str(args.ckpt))
    size = args.size or cfg["size"]
    wrapper = AppExportWrapper(model, size).eval()
    sample = torch.rand(1, size, size, 3) * 255

    with torch.no_grad():
        expected = wrapper(sample).numpy()

    args.out.parent.mkdir(parents=True, exist_ok=True)
    tflite_path = args.out.with_suffix(".tflite")
    litert_torch.convert(wrapper, (sample,)).export(str(tflite_path))

    interpreter = Interpreter(model_path=str(tflite_path))
    interpreter.allocate_tensors()
    inp = interpreter.get_input_details()[0]
    out = interpreter.get_output_details()[0]
    interpreter.set_tensor(inp["index"], sample.numpy().astype(np.float32))
    interpreter.invoke()
    got = interpreter.get_tensor(out["index"])
    score_diff = float(np.abs(got[..., 4] - expected[..., 4]).max())
    box_diff = float(np.abs(got[..., :4] - expected[..., :4]).max())
    print(f"paridade tflite x torch: score {score_diff:.2e}, caixas {box_diff:.2e} px")
    if score_diff > 1e-3 or box_diff > 0.5:
        print("ERRO: diferença acima do tolerado", file=sys.stderr)
        return 1

    digest = hashlib.sha256(tflite_path.read_bytes()).hexdigest()
    meta = {
        "file": tflite_path.name,
        "sha256": digest,
        "bytes": tflite_path.stat().st_size,
        "architecture": f"YOLOX-{cfg['variant']} (Apache-2.0, código embutido em ml/plateoff_ml/yolox)",
        "classes": ["license_plate"],
        "input": {"shape": [int(x) for x in inp["shape"]], "dtype": "float32", "layout": "NHWC", "color": "RGB",
                  "range": "0-255", "resize": "letterbox, escala única, centralizada", "pad_value": PAD_VALUE},
        "output": {"shape": [int(x) for x in out["shape"]], "dtype": "float32",
                   "fields": ["cx", "cy", "w", "h", "score"],
                   "coordinates": "pixels do tensor de entrada (antes de desfazer o letterbox)",
                   "nms": "não incluído; aplicar no app"},
        "recommended": {"conf": args.conf, "nms_iou": args.nms, "mask_expansion": 0.12},
        "parity": {"max_score_diff": score_diff, "max_box_diff_px": box_diff},
        "checkpoint": {"path": str(args.ckpt), "epoch": torch.load(args.ckpt, map_location="cpu", weights_only=False).get("epoch")},
        "training": {k: cfg.get(k) for k in ("variant", "size", "epochs", "batch", "lr", "seed", "train_images", "val_images", "init")},
        "data_manifest": cfg.get("data_manifest"),
    }
    args.out.with_suffix(".json").write_text(json.dumps(meta, indent=2, ensure_ascii=False))
    print(json.dumps({k: meta[k] for k in ("file", "sha256", "bytes", "input", "output")}, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
