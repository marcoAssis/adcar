# Third-party notices

Dependências diretas (todas Apache License 2.0):

- AndroidX: Core, Activity, Lifecycle, Navigation, Compose (UI, Material 3, Material Icons), CameraX, ExifInterface — The Android Open Source Project
- Kotlin standard library e kotlinx.coroutines — JetBrains

Nenhum modelo de ML nem dataset incorporado até o momento. Atribuições do modelo e do dataset entram aqui quando o detector for adicionado (ver `docs/MODEL_CARD.md`).

## Fontes

- **Plus Jakarta Sans** (variável, pesos 200–800), embutida em `app/src/main/res/font/plus_jakarta_sans.ttf`. Copyright 2020 The Plus Jakarta Sans Project Authors (https://github.com/tokotype/PlusJakartaSans). SIL Open Font License 1.1 — texto completo em `docs/licenses/PlusJakartaSans-OFL.txt`. Obtida de github.com/google/fonts (`ofl/plusjakartasans`).

## Marca

- Logotipo, símbolo e ícones AdCar (`adcar_*`): identidade própria do projeto, do pacote `AdCar-Brand-Kit` (conceito 05 — Movimento). Não é recurso de terceiros.
- Ilustrações do guia de fotos (`drawable-nodpi/adcar_guide_*.png`, 12 ângulos de um SUV genérico) e textos do guia: pacote próprio `AdCar-Guia-Fotos`. Só referência visual; nunca entram nas fotos exportadas.

## Dados

- **Estados e municípios do Brasil** (`app/src/main/assets/br/`): gerados da API pública de localidades do IBGE (servicodados.ibge.gov.br, `localidades/estados` e `localidades/municipios`), em 26/11/2026. Fonte: IBGE. Usados offline para a escolha estado → cidade.
