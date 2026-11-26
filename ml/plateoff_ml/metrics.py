"""Métricas orientadas a privacidade: além de precisão/recall, quanto de cada placa a máscara final cobre.

Uma placa conta como "coberta" quando a união das máscaras (detecções expandidas como no app) cobre
>= `coverage_target` da área anotada. "Imagem segura" = todas as placas cobertas e nenhuma ausente.
"""

from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

SIZE_BUCKETS = [(0.0, 0.02, "<2%"), (0.02, 0.05, "2–5%"), (0.05, 10.0, ">5%")]  # largura da placa / largura da imagem


def iou_matrix(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    if len(a) == 0 or len(b) == 0:
        return np.zeros((len(a), len(b)), dtype=np.float32)
    tl = np.maximum(a[:, None, :2], b[None, :, :2])
    br = np.minimum(a[:, None, 2:], b[None, :, 2:])
    inter = np.prod(np.clip(br - tl, 0, None), axis=2)
    area_a = np.prod(a[:, 2:] - a[:, :2], axis=1)
    area_b = np.prod(b[:, 2:] - b[:, :2], axis=1)
    return inter / (area_a[:, None] + area_b[None, :] - inter + 1e-9)


def expand(boxes: np.ndarray, fraction: float) -> np.ndarray:
    if len(boxes) == 0:
        return boxes
    c = (boxes[:, :2] + boxes[:, 2:]) / 2
    half = (boxes[:, 2:] - boxes[:, :2]) / 2 * (1 + fraction)
    return np.concatenate([c - half, c + half], axis=1)


def coverage(gt: np.ndarray, masks: np.ndarray, samples: int = 24) -> np.ndarray:
    """Fração da área de cada caixa GT coberta pela união das máscaras (amostragem em grade)."""
    out = np.zeros(len(gt), dtype=np.float32)
    if len(masks) == 0:
        return out
    t = (np.arange(samples) + 0.5) / samples
    for i, (x1, y1, x2, y2) in enumerate(gt):
        xs = x1 + t * (x2 - x1)
        ys = y1 + t * (y2 - y1)
        gx, gy = np.meshgrid(xs, ys)
        pts = np.stack([gx.ravel(), gy.ravel()], 1)
        inside = np.zeros(len(pts), dtype=bool)
        for mx1, my1, mx2, my2 in masks:
            inside |= (pts[:, 0] >= mx1) & (pts[:, 0] <= mx2) & (pts[:, 1] >= my1) & (pts[:, 1] <= my2)
        out[i] = inside.mean()
    return out


@dataclass
class Accumulator:
    iou_thr: float = 0.5
    expansion: float = 0.12
    coverage_target: float = 0.99
    tp: int = 0
    fp: int = 0
    fn: int = 0
    gt_total: int = 0
    covered: int = 0
    images: int = 0
    safe_images: int = 0
    bucket_gt: dict = field(default_factory=lambda: {b[2]: 0 for b in SIZE_BUCKETS})
    bucket_covered: dict = field(default_factory=lambda: {b[2]: 0 for b in SIZE_BUCKETS})

    def add(self, gt: np.ndarray, pred: np.ndarray, image_width: int):
        """gt, pred: [K, 4] xyxy em pixels da imagem original (pred já filtrado por score e NMS)."""
        self.images += 1
        self.gt_total += len(gt)
        ious = iou_matrix(gt, pred)
        matched_pred = set()
        for g in range(len(gt)):
            if ious.shape[1] == 0:
                break
            order = np.argsort(-ious[g])
            for p in order:
                if ious[g, p] < self.iou_thr:
                    break
                if p not in matched_pred:
                    matched_pred.add(p)
                    self.tp += 1
                    break
        self.fn += len(gt) - sum(1 for _ in matched_pred)
        self.fp += len(pred) - len(matched_pred)

        cov = coverage(gt, expand(pred, self.expansion))
        ok = cov >= self.coverage_target
        self.covered += int(ok.sum())
        if ok.all():
            self.safe_images += 1
        for g, box in enumerate(gt):
            rel = (box[2] - box[0]) / image_width
            for lo, hi, name in SIZE_BUCKETS:
                if lo <= rel < hi:
                    self.bucket_gt[name] += 1
                    self.bucket_covered[name] += int(ok[g])

    def summary(self) -> dict:
        def ratio(a, b):
            return round(a / b, 4) if b else None
        return {
            "images": self.images,
            "plates": self.gt_total,
            "precision@iou": ratio(self.tp, self.tp + self.fp),
            "recall@iou": ratio(self.tp, self.gt_total),
            "plate_coverage_rate": ratio(self.covered, self.gt_total),
            "safe_image_rate": ratio(self.safe_images, self.images),
            "false_positives": self.fp,
            "coverage_by_size": {k: ratio(self.bucket_covered[k], v) for k, v in self.bucket_gt.items()},
            "plates_by_size": dict(self.bucket_gt),
        }


def nms(boxes: np.ndarray, scores: np.ndarray, iou_thr: float) -> np.ndarray:
    order = np.argsort(-scores)
    keep = []
    while len(order):
        i = order[0]
        keep.append(i)
        if len(order) == 1:
            break
        ious = iou_matrix(boxes[i:i + 1], boxes[order[1:]])[0]
        order = order[1:][ious < iou_thr]
    return np.array(keep, dtype=np.int64)


def postprocess(raw: np.ndarray, conf: float, iou: float, scale: float, pad_x: float, pad_y: float,
                width: int, height: int) -> tuple[np.ndarray, np.ndarray]:
    """Saída do AppExportWrapper [N, 5] -> caixas xyxy na imagem original + scores. Espelha o pós-processamento do app."""
    keep = raw[:, 4] >= conf
    r = raw[keep]
    if len(r) == 0:
        return np.zeros((0, 4), np.float32), np.zeros(0, np.float32)
    boxes = np.stack([r[:, 0] - r[:, 2] / 2, r[:, 1] - r[:, 3] / 2, r[:, 0] + r[:, 2] / 2, r[:, 1] + r[:, 3] / 2], 1)
    k = nms(boxes, r[:, 4], iou)
    boxes, scores = boxes[k], r[k, 4]
    boxes = (boxes - np.array([pad_x, pad_y, pad_x, pad_y])) / scale
    boxes[:, [0, 2]] = boxes[:, [0, 2]].clip(0, width)
    boxes[:, [1, 3]] = boxes[:, [1, 3]].clip(0, height)
    return boxes.astype(np.float32), scores.astype(np.float32)
