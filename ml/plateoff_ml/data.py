"""Manifestos .jsonl, letterbox e augmentações (mosaic, escala, flip, HSV)."""

from __future__ import annotations

import io
import json
import random
from pathlib import Path

import cv2
import numpy as np
import torch
from PIL import Image, ImageCms, ImageOps
from torch.utils.data import Dataset

from .model import PAD_VALUE

MIN_BOX_PX = 2.0
TRAIN_INTERPOLATIONS = (cv2.INTER_LINEAR, cv2.INTER_LINEAR, cv2.INTER_AREA, cv2.INTER_CUBIC)


def read_manifest(path: Path) -> list[dict]:
    root = path.parent
    items = []
    with path.open() as f:
        for line in f:
            if line.strip():
                item = json.loads(line)
                item["path"] = str(root / item["image"])
                items.append(item)
    return items


_SRGB = None


def load_rgb(path: str) -> np.ndarray:
    """RGB uint8 em sRGB com orientação EXIF aplicada — igual ao ImageLoader do app.

    Imagens com perfil ICC são convertidas para sRGB (o Android faz isso na decodificação); o OpenCV ignoraria o
    perfil e o modelo veria cores diferentes das do app.
    """
    global _SRGB
    with Image.open(path) as im:
        icc = im.info.get("icc_profile")
        if icc:
            if _SRGB is None:
                _SRGB = ImageCms.createProfile("sRGB")
            im = ImageOps.exif_transpose(im)
            try:
                src = ImageCms.ImageCmsProfile(io.BytesIO(icc))
                converted = ImageCms.profileToProfile(im.convert("RGB") if im.mode not in ("RGB", "CMYK") else im,
                                                      src, _SRGB, outputMode="RGB")
                return np.asarray(converted, dtype=np.uint8).copy()
            except (ImageCms.PyCMSError, OSError, ValueError):
                # Perfil inválido ou incompatível com a imagem (ex.: perfil CMYK/cinza num JPEG RGB): o Android
                # descarta o perfil e decodifica como sRGB — fazemos igual.
                pass
    img = cv2.imread(path, cv2.IMREAD_COLOR)  # aplica EXIF
    if img is None:
        raise IOError(f"falha ao ler {path}")
    return cv2.cvtColor(img, cv2.COLOR_BGR2RGB)


def letterbox(img: np.ndarray, size: int) -> tuple[np.ndarray, float, float, float]:
    """Mesmo algoritmo do app (core/geometry/Letterbox.kt): escala única, imagem centralizada, pad 114."""
    h, w = img.shape[:2]
    scale = min(size / w, size / h)
    # Arredondamento "meio para cima" (int(x + 0.5)), igual a roundToInt() do Kotlin; round() do Python é bancário.
    nw, nh = int(w * scale + 0.5), int(h * scale + 0.5)
    resized = cv2.resize(img, (nw, nh), interpolation=cv2.INTER_LINEAR)
    canvas = np.full((size, size, 3), PAD_VALUE, dtype=np.uint8)
    pad_x, pad_y = (size - nw) / 2, (size - nh) / 2
    x0, y0 = int(pad_x), int(pad_y)
    canvas[y0:y0 + nh, x0:x0 + nw] = resized
    return canvas, scale, float(x0), float(y0)


def _clip_boxes(boxes: np.ndarray, w: int, h: int) -> np.ndarray:
    if len(boxes) == 0:
        return boxes.reshape(0, 4)
    boxes = boxes.copy()
    boxes[:, [0, 2]] = boxes[:, [0, 2]].clip(0, w)
    boxes[:, [1, 3]] = boxes[:, [1, 3]].clip(0, h)
    keep = ((boxes[:, 2] - boxes[:, 0]) >= MIN_BOX_PX) & ((boxes[:, 3] - boxes[:, 1]) >= MIN_BOX_PX)
    return boxes[keep]


def _hsv(img: np.ndarray, hgain=0.015, sgain=0.6, vgain=0.4) -> np.ndarray:
    r = np.random.uniform(-1, 1, 3) * [hgain, sgain, vgain] + 1
    hue, sat, val = cv2.split(cv2.cvtColor(img, cv2.COLOR_RGB2HSV))
    x = np.arange(0, 256, dtype=r.dtype)
    lut_h = ((x * r[0]) % 180).astype(np.uint8)
    lut_s = np.clip(x * r[1], 0, 255).astype(np.uint8)
    lut_v = np.clip(x * r[2], 0, 255).astype(np.uint8)
    merged = cv2.merge((cv2.LUT(hue, lut_h), cv2.LUT(sat, lut_s), cv2.LUT(val, lut_v)))
    return cv2.cvtColor(merged, cv2.COLOR_HSV2RGB)


class PlateDataset(Dataset):
    """Retorna (imagem CHW float32 0–255 RGB, alvos [M, 5] = cls, cx, cy, w, h em pixels)."""

    def __init__(self, manifest: Path, size: int, train: bool, mosaic_prob: float = 0.5,
                 scale_range=(0.5, 1.5), max_labels: int = 64):
        self.items = read_manifest(manifest)
        self.size = size
        self.train = train
        self.mosaic_prob = mosaic_prob
        self.scale_range = scale_range
        self.max_labels = max_labels

    def __len__(self) -> int:
        return len(self.items)

    def _raw(self, idx: int) -> tuple[np.ndarray, np.ndarray]:
        item = self.items[idx]
        img = load_rgb(item["path"])
        boxes = np.array(item["boxes"], dtype=np.float32).reshape(-1, 4)
        # Fotos grandes: reduz antes para não gastar CPU com pixels que o letterbox descartaria.
        h, w = img.shape[:2]
        s = (self.size * 1.5) / max(h, w)
        if s < 1:
            img = cv2.resize(img, (round(w * s), round(h * s)), interpolation=cv2.INTER_AREA)
            boxes = boxes * s
        return img, boxes

    def _random_scaled(self, idx: int, target: int) -> tuple[np.ndarray, np.ndarray]:
        """Imagem com escala aleatória colocada em posição aleatória de um canvas target×target."""
        img, boxes = self._raw(idx)
        h, w = img.shape[:2]
        scale = min(target / w, target / h) * random.uniform(*self.scale_range)
        nw, nh = max(1, round(w * scale)), max(1, round(h * scale))
        # Interpolação sorteada: o modelo não pode depender do filtro exato de redimensionamento do aparelho.
        interp = random.choice(TRAIN_INTERPOLATIONS)
        img = cv2.resize(img, (nw, nh), interpolation=interp)
        boxes = boxes * scale
        canvas = np.full((target, target, 3), PAD_VALUE, dtype=np.uint8)
        dx = random.randint(min(0, target - nw), max(0, target - nw))
        dy = random.randint(min(0, target - nh), max(0, target - nh))
        sx0, sy0 = max(0, -dx), max(0, -dy)
        cx0, cy0 = max(0, dx), max(0, dy)
        cw, ch = min(nw - sx0, target - cx0), min(nh - sy0, target - cy0)
        canvas[cy0:cy0 + ch, cx0:cx0 + cw] = img[sy0:sy0 + ch, sx0:sx0 + cw]
        boxes = boxes + np.array([dx, dy, dx, dy], dtype=np.float32)
        return canvas, _clip_boxes(boxes, target, target)

    def _mosaic(self, idx: int) -> tuple[np.ndarray, np.ndarray]:
        s = self.size
        half = s // 2
        canvas = np.full((s, s, 3), PAD_VALUE, dtype=np.uint8)
        all_boxes = []
        ids = [idx] + random.choices(range(len(self.items)), k=3)
        for k, i in enumerate(ids):
            tile, boxes = self._random_scaled(i, half)
            ox, oy = (k % 2) * half, (k // 2) * half
            canvas[oy:oy + half, ox:ox + half] = tile
            if len(boxes):
                all_boxes.append(boxes + np.array([ox, oy, ox, oy], dtype=np.float32))
        boxes = np.concatenate(all_boxes) if all_boxes else np.zeros((0, 4), np.float32)
        return canvas, boxes

    def __getitem__(self, idx: int):
        if self.train:
            if random.random() < self.mosaic_prob:
                img, boxes = self._mosaic(idx)
            else:
                img, boxes = self._random_scaled(idx, self.size)
            img = _hsv(img)
            if random.random() < 0.5:
                img = img[:, ::-1].copy()
                if len(boxes):
                    boxes[:, [0, 2]] = self.size - boxes[:, [2, 0]]
        else:
            raw = load_rgb(self.items[idx]["path"])
            img, scale, px, py = letterbox(raw, self.size)
            boxes = np.array(self.items[idx]["boxes"], dtype=np.float32).reshape(-1, 4)
            boxes = _clip_boxes(boxes * scale + np.array([px, py, px, py], dtype=np.float32), self.size, self.size)

        targets = np.zeros((self.max_labels, 5), dtype=np.float32)
        boxes = boxes[: self.max_labels]
        if len(boxes):
            targets[: len(boxes), 1] = (boxes[:, 0] + boxes[:, 2]) / 2
            targets[: len(boxes), 2] = (boxes[:, 1] + boxes[:, 3]) / 2
            targets[: len(boxes), 3] = boxes[:, 2] - boxes[:, 0]
            targets[: len(boxes), 4] = boxes[:, 3] - boxes[:, 1]
        tensor = torch.from_numpy(np.ascontiguousarray(img.transpose(2, 0, 1))).float()
        return tensor, torch.from_numpy(targets), idx
