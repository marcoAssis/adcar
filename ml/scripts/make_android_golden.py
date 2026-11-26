#!/usr/bin/env python3
"""Gera fixtures do teste instrumentado do app (GoldenDetectorTest): modelo, imagens e caixas esperadas.

  python scripts/make_android_golden.py --model export/smoke/plate_detector.tflite --data data/overfit --split train \
      --count 6 --out ../app/src/androidTest/assets/golden

As caixas esperadas vêm do mesmo pré/pós-processamento usado na avaliação (data.letterbox + metrics.postprocess).
O app precisa reproduzi-las: é a prova de que o letterbox, a ordem de canais e o NMS do Kotlin batem com o treino.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import shutil
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from plateoff_ml.data import letterbox, load_rgb, read_manifest  # noqa: E402
from plateoff_ml.metrics import postprocess  # noqa: E402


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", type=Path, required=True)
    ap.add_argument("--data", type=Path, required=True)
    ap.add_argument("--split", default="train")
    ap.add_argument("--count", type=int, default=6)
    ap.add_argument("--conf", type=float, default=0.25)
    ap.add_argument("--nms", type=float, default=0.45)
    ap.add_argument("--out", type=Path, required=True)
    args = ap.parse_args()

    from ai_edge_litert.interpreter import Interpreter

    interpreter = Interpreter(model_path=str(args.model))
    interpreter.allocate_tensors()
    inp, out = interpreter.get_input_details()[0], interpreter.get_output_details()[0]
    size = int(inp["shape"][1])

    attribution = {}
    attr_file = args.data / "ATTRIBUTION.csv"
    if not attr_file.exists():
        attr_file = (args.data / "images").resolve().parent / "ATTRIBUTION.csv"
    if attr_file.exists():
        with attr_file.open(newline="") as f:
            attribution = {r["image_id"]: r for r in csv.DictReader(f)}

    args.out.mkdir(parents=True, exist_ok=True)
    cases = []
    for item in read_manifest(args.data / f"{args.split}.jsonl"):
        if len(cases) >= args.count:
            break
        img = load_rgb(item["path"])
        boxed, scale, px, py = letterbox(img, size)
        interpreter.set_tensor(inp["index"], boxed[None].astype(np.float32))
        interpreter.invoke()
        raw = interpreter.get_tensor(out["index"])[0]
        h, w = img.shape[:2]
        boxes, scores = postprocess(raw, args.conf, args.nms, scale, px, py, w, h)
        name = Path(item["path"]).name
        shutil.copyfile(item["path"], args.out / name)
        cases.append({
            "image": name, "width": w, "height": h,
            "detections": [{"box": [round(float(v), 2) for v in b], "score": round(float(s), 4)} for b, s in zip(boxes, scores)],
        })

    shutil.copyfile(args.model, args.out / "model.tflite")
    golden = {
        "model_sha256": hashlib.sha256(args.model.read_bytes()).hexdigest(),
        "conf": args.conf, "nms": args.nms, "input_size": size,
        "note": "Modelo de teste (overfit), não o modelo de produção.",
        "cases": cases,
    }
    (args.out / "expected.json").write_text(json.dumps(golden, indent=2))
    with (args.out / "ATTRIBUTION.csv").open("w", newline="") as f:
        wr = csv.writer(f)
        wr.writerow(["file", "author", "original_url", "license"])
        for c in cases:
            a = attribution.get(Path(c["image"]).stem, {})
            wr.writerow([c["image"], a.get("author", ""), a.get("original_url", ""), a.get("license", "")])
    print(json.dumps({"cases": len(cases), "detections": sum(len(c["detections"]) for c in cases),
                      "scores": [[d["score"] for d in c["detections"]] for c in cases]}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
