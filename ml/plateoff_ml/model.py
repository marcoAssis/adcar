"""Construção do YOLOX para uma classe e o wrapper de exportação usado pelo app."""

from __future__ import annotations

import torch
import torch.nn as nn

from .yolox import YOLOPAFPN, YOLOX, YOLOXHead

# depth, width, depthwise — mesmas proporções dos exps oficiais do YOLOX.
VARIANTS = {
    "nano": (0.33, 0.25, True),
    "tiny": (0.33, 0.375, False),
    "s": (0.33, 0.50, False),
}
NUM_CLASSES = 1
PAD_VALUE = 114  # cinza do letterbox; o app precisa usar o mesmo valor


def build_model(variant: str) -> YOLOX:
    depth, width, depthwise = VARIANTS[variant]
    in_channels = [256, 512, 1024]
    backbone = YOLOPAFPN(depth, width, in_channels=in_channels, act="silu", depthwise=depthwise)
    head = YOLOXHead(NUM_CLASSES, width, in_channels=in_channels, act="silu", depthwise=depthwise)
    model = YOLOX(backbone, head)
    for m in model.modules():
        if isinstance(m, nn.BatchNorm2d):
            m.eps = 1e-3
            m.momentum = 0.03
    model.head.initialize_biases(1e-2)
    return model


class AppExportWrapper(nn.Module):
    """Contrato do .tflite consumido pelo app.

    Entrada:  float32 [1, S, S, 3], RGB, valores 0–255, imagem em letterbox (pad 114, centralizada).
    Saída:    float32 [1, N, 5] = (cx, cy, w, h, score) em pixels do tensor de entrada; score = obj × cls.
    NMS e conversão para a imagem original ficam no app.
    """

    def __init__(self, model: YOLOX, size: int):
        super().__init__()
        self.model = model
        self.model.head.decode_in_inference = False
        grids, strides = [], []
        for stride in model.head.strides:
            n = size // stride
            yv, xv = torch.meshgrid(torch.arange(n), torch.arange(n), indexing="ij")
            grids.append(torch.stack((xv, yv), 2).view(-1, 2))
            strides.append(torch.full((n * n, 1), float(stride)))
        self.register_buffer("grid", torch.cat(grids).float().unsqueeze(0))
        self.register_buffer("stride", torch.cat(strides).unsqueeze(0))

    def forward(self, x: torch.Tensor) -> torch.Tensor:
        x = x.permute(0, 3, 1, 2)
        raw = self.model(x)  # [1, N, 6]: reg(4) cru, obj e cls já com sigmoid
        xy = (raw[..., 0:2] + self.grid) * self.stride
        wh = torch.exp(raw[..., 2:4]) * self.stride
        score = raw[..., 4:5] * raw[..., 5:6]
        return torch.cat([xy, wh, score], dim=-1)


def load_checkpoint(path: str, map_location="cpu") -> tuple[YOLOX, dict]:
    ckpt = torch.load(path, map_location=map_location, weights_only=False)
    cfg = ckpt["config"]
    model = build_model(cfg["variant"])
    model.load_state_dict(ckpt["ema"] if ckpt.get("ema") is not None else ckpt["model"])
    model.eval()
    return model, cfg
