# Model card — detector de placas

**Estado:** nenhum modelo incorporado. Pipeline de treino pronto e verificado em `ml/` (ver `ml/README.md`); falta o treino completo.

## Plano
- Classe única `license_plate`, sem OCR.
- Dataset base: Open Images V7, classe *Vehicle registration plate* (anotações CC BY 4.0; imagens com licença declarada por item, a conferir e atribuir). Complemento: fotos brasileiras com direito de uso documentado.
- Arquitetura escolhida: YOLOX-nano (Apache-2.0, código embutido em `ml/plateoff_ml/yolox`, treino do zero). Alternativas se não atingir a meta: YOLOX-tiny, entrada maior, tiling.
- Conversão: `litert-torch` (PyTorch → `.tflite`, sem TensorFlow).
- Descartados: pesos/código Ultralytics (AGPL-3.0) e `qualcomm/License-Plates-Detector-Model` (dados regionais, licença própria) — salvo licença comercial.

## A preencher quando houver modelo
Origem e licença dos pesos e dados · hash SHA-256 do `.tflite` · entrada (tamanho, normalização, ordem de canais) · saída e NMS · thresholds e como foram escolhidos · métricas por região (seção 6.3 do plano) · latência por aparelho · limitações conhecidas.
