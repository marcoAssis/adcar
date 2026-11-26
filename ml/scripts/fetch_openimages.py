#!/usr/bin/env python3
"""Baixa do Open Images V7 as imagens com a classe "Vehicle registration plate" e gera manifestos.

Licenças: anotações CC BY 4.0 (Google); imagens com licença por item (hoje todas CC BY 2.0 no Flickr).
O script grava ATTRIBUTION.csv com autor, URL e licença de cada imagem usada; mantenha-o junto ao modelo.

Filtros:
- descarta imagens com rotação EXIF declarada (as caixas não batem com o arquivo bruto);
- descarta imagens com caixa "IsGroupOf" de placa (caixa única cobrindo várias placas: alvo ruim para treino).

Saída (em --out):
  images/<split>/<id>.jpg
  <split>.jsonl          uma linha por imagem: {"image", "width", "height", "boxes": [[x1,y1,x2,y2] px], ...}
  ATTRIBUTION.csv
  MANIFEST.json          contagens, filtros, sha256 dos manifestos

Uso:
  python scripts/fetch_openimages.py --out data/openimages                 # tudo (~6–7 mil imagens)
  python scripts/fetch_openimages.py --out data/smoke --limit 40 --splits validation test
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import io
import json
import sys
import time
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

import requests
from PIL import Image
from tqdm import tqdm

PLATE_MID = "/m/01jfm_"
BBOX_URLS = {
    "train": "https://storage.googleapis.com/openimages/v6/oidv6-train-annotations-bbox.csv",
    "validation": "https://storage.googleapis.com/openimages/v5/validation-annotations-bbox.csv",
    "test": "https://storage.googleapis.com/openimages/v5/test-annotations-bbox.csv",
}
INFO_URLS = {
    "train": "https://storage.googleapis.com/openimages/2018_04/train/train-images-boxable-with-rotation.csv",
    "validation": "https://storage.googleapis.com/openimages/2018_04/validation/validation-images-with-rotation.csv",
    "test": "https://storage.googleapis.com/openimages/2018_04/test/test-images-with-rotation.csv",
}
IMAGE_URL = "https://open-images-dataset.s3.amazonaws.com/{split}/{image_id}.jpg"


def stream_filtered_csv(url: str, cache: Path, keep) -> list[dict]:
    """Lê um CSV remoto em streaming (alguns têm GBs) e guarda em cache só as linhas que passam em `keep`."""
    if cache.exists():
        with cache.open(newline="") as f:
            return list(csv.DictReader(f))
    cache.parent.mkdir(parents=True, exist_ok=True)
    rows: list[dict] = []
    with requests.get(url, stream=True, timeout=60) as r:
        r.raise_for_status()
        total = int(r.headers.get("content-length", 0))
        lines = r.iter_lines(decode_unicode=True)
        header = next(lines)
        fields = next(csv.reader([header]))
        with tqdm(total=total, unit="B", unit_scale=True, desc=f"filtrando {url.rsplit('/', 1)[-1]}") as bar:
            for line in lines:
                bar.update(len(line) + 1)
                if not line:
                    continue
                row = dict(zip(fields, next(csv.reader([line]))))
                if keep(row):
                    rows.append(row)
    tmp = cache.with_suffix(".tmp")
    with tmp.open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=fields)
        w.writeheader()
        w.writerows(rows)
    tmp.rename(cache)
    return rows


def download(url: str, target: Path, retries: int = 3) -> bool:
    if target.exists() and target.stat().st_size > 0:
        return True
    for attempt in range(retries):
        try:
            r = requests.get(url, timeout=60)
            if r.status_code == 200 and r.content:
                Image.open(io.BytesIO(r.content)).verify()
                tmp = target.with_suffix(".part")
                tmp.write_bytes(r.content)
                tmp.rename(target)
                return True
        except Exception:
            pass
        time.sleep(1.5 * (attempt + 1))
    return False


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def process_split(split: str, out: Path, limit: int | None, workers: int, attribution: list[dict]) -> dict:
    cache = out / "_cache"
    boxes = stream_filtered_csv(BBOX_URLS[split], cache / f"{split}-plate-bbox.csv", lambda r: r["LabelName"] == PLATE_MID)
    by_image: dict[str, list[dict]] = {}
    for b in boxes:
        by_image.setdefault(b["ImageID"], []).append(b)
    ids = set(by_image)
    info = {r["ImageID"]: r for r in stream_filtered_csv(INFO_URLS[split], cache / f"{split}-plate-info.csv", lambda r: r["ImageID"] in ids)}

    stats = {"images_with_plates": len(ids), "boxes": len(boxes), "dropped_rotation": 0, "dropped_group_of": 0,
             "dropped_no_info": 0, "dropped_download": 0}
    candidates = []
    for image_id in sorted(ids):
        meta = info.get(image_id)
        if meta is None:
            stats["dropped_no_info"] += 1
            continue
        if meta.get("Rotation", "").strip() not in ("", "0", "0.0"):
            stats["dropped_rotation"] += 1
            continue
        if any(b["IsGroupOf"] == "1" for b in by_image[image_id]):
            stats["dropped_group_of"] += 1
            continue
        candidates.append(image_id)
    if limit:
        candidates = candidates[:limit]

    img_dir = out / "images" / split
    img_dir.mkdir(parents=True, exist_ok=True)
    ok: list[str] = []
    with ThreadPoolExecutor(max_workers=workers) as pool:
        futures = {pool.submit(download, IMAGE_URL.format(split=split, image_id=i), img_dir / f"{i}.jpg"): i for i in candidates}
        for fut in tqdm(as_completed(futures), total=len(futures), desc=f"baixando {split}"):
            (ok if fut.result() else []).append(futures[fut])
    stats["dropped_download"] = len(candidates) - len(ok)

    manifest = out / f"{split}.jsonl"
    n_boxes = 0
    with manifest.open("w") as f:
        for image_id in sorted(ok):
            path = img_dir / f"{image_id}.jpg"
            with Image.open(path) as im:
                width, height = im.size
            px_boxes = []
            for b in by_image[image_id]:
                x1, x2 = float(b["XMin"]) * width, float(b["XMax"]) * width
                y1, y2 = float(b["YMin"]) * height, float(b["YMax"]) * height
                if x2 - x1 >= 1 and y2 - y1 >= 1:
                    px_boxes.append([round(x1, 2), round(y1, 2), round(x2, 2), round(y2, 2)])
            n_boxes += len(px_boxes)
            meta = info[image_id]
            f.write(json.dumps({
                "image": str(path.relative_to(out)),
                "width": width,
                "height": height,
                "boxes": px_boxes,
                "source": f"openimages-v7/{split}",
                "id": image_id,
            }) + "\n")
            attribution.append({
                "image_id": image_id, "split": split, "author": meta.get("Author", ""),
                "author_url": meta.get("AuthorProfileURL", ""), "title": meta.get("Title", ""),
                "original_url": meta.get("OriginalLandingURL", ""), "license": meta.get("License", ""),
            })
    stats.update({"images_kept": len(ok), "boxes_kept": n_boxes, "manifest_sha256": sha256(manifest)})
    return stats


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--splits", nargs="+", default=["train", "validation", "test"], choices=list(BBOX_URLS))
    ap.add_argument("--limit", type=int, default=None, help="máximo de imagens por split (teste rápido)")
    ap.add_argument("--workers", type=int, default=16)
    args = ap.parse_args()

    args.out.mkdir(parents=True, exist_ok=True)
    attribution: list[dict] = []
    report = {"dataset": "Open Images V7", "class": "Vehicle registration plate", "mid": PLATE_MID,
              "annotations_license": "CC BY 4.0", "filters": ["rotation != 0 removed", "IsGroupOf plate removed"],
              "limit": args.limit, "splits": {}}
    for split in args.splits:
        report["splits"][split] = process_split(split, args.out, args.limit, args.workers, attribution)
        print(split, json.dumps(report["splits"][split]), file=sys.stderr)

    licenses = sorted({a["license"] for a in attribution})
    report["image_licenses"] = licenses
    with (args.out / "ATTRIBUTION.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(attribution[0]) if attribution else ["image_id"])
        w.writeheader()
        w.writerows(attribution)
    (args.out / "MANIFEST.json").write_text(json.dumps(report, indent=2))
    non_by = [l for l in licenses if "licenses/by/" not in l]
    if non_by:
        print(f"ATENÇÃO: licenças fora de CC BY encontradas: {non_by}", file=sys.stderr)
    print(json.dumps(report, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
