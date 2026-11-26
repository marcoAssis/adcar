# YOLOX (código embutido)

Fonte: https://github.com/Megvii-BaseDetection/YOLOX, commit `6ddff4824372906469a7fae2dc3206c7aa4bbaee` (2025-06-08).
Licença: Apache License 2.0 (arquivo `LICENSE` nesta pasta). Copyright (c) Megvii Inc.

Arquivos copiados de `yolox/models/`: network_blocks.py, darknet.py, yolo_pafpn.py, yolo_head.py, losses.py, yolox.py.

Modificações:
- `yolo_head.py`: `loguru` trocado por `logging`; imports apontam para `utils.py` local; removido o método de depuração `visualize_assign_result`.
- `utils.py`: novo, com `bboxes_iou`, `cxcywh2xyxy` e `meshgrid` extraídos de `yolox/utils/boxes.py` e `yolox/utils/compat.py`.

Nenhum peso pré-treinado do YOLOX é usado: o treino parte de inicialização aleatória.
- `yolo_head.py`: `torch.cuda.amp.autocast` (obsoleto) trocado por `torch.amp.autocast("cuda")`.
