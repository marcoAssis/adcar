# ml/ — detector de placas do PlateOff

Pipeline reproduzível: **Open Images V7 → YOLOX (código Apache-2.0 embutido) → `.tflite` (LiteRT) → avaliação**.
Nenhum peso de terceiros: o treino parte do zero.

## Ambiente local (CPU; para exportar e avaliar)

```bash
cd ml
uv venv --python 3.11 .venv
uv pip install --python .venv/bin/python --index-strategy unsafe-best-match \
  --extra-index-url https://download.pytorch.org/whl/cpu -r requirements-export.txt
```

`litert-torch 0.10` exige `torch < 2.15`. A GPU local (MX550, 2 GB) não serve para o treino completo: use o Colab.

## Passos

| # | Comando | Onde |
|---|---|---|
| 1 | `python scripts/fetch_openimages.py --out data/openimages` | Colab (ou local) |
| 2 | `python scripts/train.py --data data/openimages --variant nano --size 640 --epochs 120 --out runs/nano640` | Colab GPU |
| 3 | `python scripts/export_tflite.py --ckpt runs/nano640/best.pt --out export/nano640/plate_detector` | local ou Colab |
| 4 | `python scripts/eval_tflite.py --model export/nano640/plate_detector.tflite --data data/openimages --split test --report export/nano640/eval-test.md` | local ou Colab |

Colab: `scripts/pack_for_colab.sh` → enviar `plateoff-ml.zip` para `MyDrive/PlateOff/` → abrir `colab/PlateOff_train.ipynb`.

Splits: `train` treina, `validation` escolhe o checkpoint e o threshold, `test` só para o relatório final.

## Contrato do `.tflite` (o app precisa seguir à risca)

- Entrada `float32 [1, S, S, 3]`, NHWC, **RGB 0–255** (sem normalizar).
- Letterbox: escala `min(S/w, S/h)`, tamanho `int(w·escala + 0.5)` (arredonda meio para cima), offset `floor((S − novo)/2)`, fundo **114**, redimensionamento bilinear.
- Saída `float32 [1, N, 5]` = `cx, cy, w, h, score` em pixels do tensor; `score = obj × cls`.
- App aplica: filtro por score → NMS (IoU 0,45) → desfaz letterbox → expande 12% → máscaras.
- Cores: imagens com perfil ICC são convertidas para sRGB antes de tudo (o Android faz isso ao decodificar; `data.load_rgb` faz com LittleCMS).
- Referência em Python: `plateoff_ml/data.py::letterbox` e `plateoff_ml/metrics.py::postprocess`.
- Paridade com o app: `scripts/make_android_golden.py` gera as fixtures de `app/src/androidTest/assets/golden/`; o `GoldenDetectorTest` confere no aparelho/emulador.

O `.json` gerado ao lado do `.tflite` guarda sha256, contrato, thresholds e o manifesto dos dados.

## Métricas

`plateoff_ml/metrics.py` mede o que importa para privacidade, além de precisão/recall:
- **placas cobertas**: a máscara expandida cobre ≥ 99% da área anotada;
- **imagens seguras**: todas as placas da imagem cobertas;
- cobertura por tamanho de placa (< 2%, 2–5%, > 5% da largura da imagem).

## Verificações já feitas (25/11/2026, CPU local)

- Coleta: validação 724 imagens com placa (987 caixas), teste 2.065 (2.843); todas CC BY 2.0; 2 + 6 descartadas por `IsGroupOf`.
- Augmentações (mosaic, escala, flip, HSV): caixas conferidas visualmente.
- Overfit em 16 imagens (Adam, 400 passos, 320 px): recall 95%, placas cobertas 91%. Prova que alvos, perda e decodificação estão corretos.
- SGD com lr da receita, 240 passos: não aprendeu ainda (esperado do zero com poucas iterações). Daí a opção `--optimizer adamw`.
- Exportação `.tflite`: paridade com PyTorch ≤ 1e-7 no score; métricas do `.tflite` idênticas às do PyTorch. Nano 320 ≈ 4 MB.

- Paridade app × Python (emulador API 36): caixas com IoU ≥ 0,92 em 6 imagens. Duas divergências encontradas e corrigidas: filtro de redimensionamento do Skia (trocado por bilinear igual ao OpenCV) e perfil ICC ignorado pelo OpenCV (agora convertido para sRGB nos dois lados). O treino sorteia a interpolação (LINEAR/AREA/CUBIC) para o modelo não depender dela.

**Ainda não feito:** treino completo, métricas reais, benchmark em aparelho, FP16/INT8, tiling para placas pequenas, fotos brasileiras.

## Licenças

- Código de modelo: YOLOX, Apache-2.0 — `plateoff_ml/yolox/LICENSE` e `NOTICE.md` (lista de modificações).
- Dados: Open Images V7 — anotações CC BY 4.0, imagens CC BY 2.0. `ATTRIBUTION.csv` (gerado pela coleta) acompanha o modelo.
- **Pesos pré-treinados COCO do YOLOX** (`--init`) aceleram o treino, mas o COCO inclui imagens com licenças variadas; só usar após decisão explícita.
- Sem negativos (imagens sem placa) por enquanto: o Open Images não garante que imagens sem o rótulo não tenham placas. Falsos positivos precisam de um conjunto próprio.
