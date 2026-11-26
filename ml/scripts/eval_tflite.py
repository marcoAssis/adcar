#!/usr/bin/env python3
"""Avalia o .tflite exportado num manifesto, com o mesmo pré/pós-processamento do app, e varre thresholds.

  python scripts/eval_tflite.py --model export/nano640/plate_detector.tflite --data data/openimages --split test \
      --report reports/nano640-test.md

Métrica principal: taxa de placas cobertas (máscara expandida cobre >= 99% da placa) e taxa de imagens seguras
(todas as placas cobertas). Latência medida aqui é de desktop e NÃO vale como medida de aparelho.
"""

from __future__ import annotations

import argparse
import json
import sys
import time
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from plateoff_ml.data import letterbox, load_rgb, read_manifest  # noqa: E402
from plateoff_ml.metrics import Accumulator, postprocess  # noqa: E402

THRESHOLDS = [0.10, 0.15, 0.20, 0.25, 0.30, 0.35, 0.40, 0.50]


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", type=Path, required=True)
    ap.add_argument("--data", type=Path, required=True)
    ap.add_argument("--split", default="test")
    ap.add_argument("--nms", type=float, default=0.45)
    ap.add_argument("--expansion", type=float, default=0.12)
    ap.add_argument("--limit", type=int, default=None)
    ap.add_argument("--report", type=Path, default=None, help="relatório markdown (+ .json ao lado)")
    args = ap.parse_args()

    from ai_edge_litert.interpreter import Interpreter

    interpreter = Interpreter(model_path=str(args.model))
    interpreter.allocate_tensors()
    inp = interpreter.get_input_details()[0]
    out = interpreter.get_output_details()[0]
    size = int(inp["shape"][1])

    items = read_manifest(args.data / f"{args.split}.jsonl")[: args.limit]
    accs = {t: Accumulator(expansion=args.expansion) for t in THRESHOLDS}
    latencies = []
    for item in items:
        img = load_rgb(item["path"])
        boxed, scale, px, py = letterbox(img, size)
        interpreter.set_tensor(inp["index"], boxed[None].astype(np.float32))
        t0 = time.perf_counter()
        interpreter.invoke()
        latencies.append((time.perf_counter() - t0) * 1000)
        raw = interpreter.get_tensor(out["index"])[0]
        h, w = img.shape[:2]
        gt = np.array(item["boxes"], dtype=np.float32).reshape(-1, 4)
        # As anotações referem-se às dimensões do manifesto; reescala se o arquivo lido tiver outro tamanho.
        if (w, h) != (item["width"], item["height"]):
            gt = gt * np.array([w / item["width"], h / item["height"]] * 2, dtype=np.float32)
        for t, acc in accs.items():
            boxes, _ = postprocess(raw, t, args.nms, scale, px, py, w, h)
            acc.add(gt, boxes, w)

    rows = {t: a.summary() for t, a in accs.items()}
    lat = {"p50_ms": round(float(np.percentile(latencies, 50)), 1), "p90_ms": round(float(np.percentile(latencies, 90)), 1),
           "note": "desktop CPU (XNNPACK); não representa aparelho"}
    result = {"model": str(args.model), "split": args.split, "images": len(items), "input_size": size,
              "nms": args.nms, "expansion": args.expansion, "latency": lat, "by_threshold": rows}

    lines = [
        f"# Avaliação {args.model.name} — {args.split}",
        "",
        f"Imagens: {len(items)} · entrada {size}×{size} · NMS IoU {args.nms} · expansão da máscara {args.expansion:.0%}",
        f"Latência desktop: p50 {lat['p50_ms']} ms, p90 {lat['p90_ms']} ms (não vale para aparelho)",
        "",
        "| conf | placas cobertas | imagens seguras | recall@IoU0.5 | precisão@IoU0.5 | FP | cobertas <2% | 2–5% | >5% |",
        "|---|---|---|---|---|---|---|---|---|",
    ]
    for t, s in rows.items():
        c = s["coverage_by_size"]
        lines.append(f"| {t:.2f} | {s['plate_coverage_rate']} | {s['safe_image_rate']} | {s['recall@iou']} | "
                     f"{s['precision@iou']} | {s['false_positives']} | {c['<2%']} | {c['2–5%']} | {c['>5%']} |")
    sizes = next(iter(rows.values()))["plates_by_size"]
    lines += ["", f"Placas por tamanho (largura relativa): {sizes}", "",
              "Meta do plano 1.2 (seção 6.3): recall ≥ 95% no conjunto Brasil de anúncios. Open Images NÃO é esse "
              "conjunto: serve como baseline internacional."]
    report = "\n".join(lines)
    print(report)
    if args.report:
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report + "\n")
        args.report.with_suffix(".json").write_text(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
