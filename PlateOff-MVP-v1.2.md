# PlateOff — Plano de implementação do MVP Android

**Produto:** King Apps
**Nome de trabalho:** PlateOff (validar marca, domínio e disponibilidade na Play antes da publicação)
**Distribuição:** Google Play; teste fechado e lançamento inicial no Brasil, expansão global depois da validação
**Versão do plano:** 1.2 — MVP de fotos; vídeo em v1.1 do app

### Mudanças em relação ao plano 1.1

| Tema | 1.1 | 1.2 | Motivo |
|---|---|---|---|
| Vídeo | P0 do MVP | **v1.1 do app**; no MVP só spike de viabilidade | Vídeo custa 3–4× o fluxo de fotos e bloquearia a validação do produto |
| Modelo | Investigar `placa-br-yolov11` / Qualcomm | **Treino próprio** com dataset de licença aberta e arquitetura Apache-2.0 | Pesos Ultralytics são AGPL-3.0; modelo Qualcomm é regional e tem licença própria |
| Idiomas | 10 antes da publicação | **pt-BR, en, es** no lançamento; outros 7 após validação | Coerente com “validar primeiro no Brasil” |
| Monetização | AdMob + Billing P1 | **Sem anúncios no MVP**; Premium (compra única) só depois da validação | Data Safety simples, mensagem “100% offline” verdadeira |
| Geometria | `NormalizedRect` + rotação | **Centro + tamanho normalizados, rotação aplicada em pixels** | Rotação em espaço normalizado distorce imagens não quadradas |
| Crash reporting | Indefinido | **Nenhum SDK**; usar Android Vitals | Zero SDK de terceiros com acesso ao processo |

## 1. Missão do produto

Câmera inteligente para fotografar veículos destinados a anúncios, ocultando automaticamente as placas antes de salvar ou compartilhar. Experiência: **fotografe ou importe → revise → salve ou compartilhe**.

Público: vendedores particulares, lojistas, revendedores, fotógrafos automotivos. Não integrar marketplaces; usar o compartilhamento nativo do Android.

O núcleo funciona em modo avião, sem cadastro, backend, OCR, reconhecimento de caracteres, modelos remotos ou upload de imagens. Compras (pós-MVP) são opcionais e nunca dependência do editor.

## 2. Regras para o agente

- Inspecionar repositório, `AGENTS.md`, configurações e padrões antes de modificar. Projeto novo: Android nativo enxuto, seguindo o padrão dos apps King (catálogo Gradle, AGP 9.x, Compose BOM).
- Não criar backend, Firebase, autenticação, banco remoto, IA externa ou microserviços.
- Versões estáveis fixadas no catálogo Gradle. Conferir target SDK exigido pela Play Console na publicação (provável API 36 em 2026).
- `minSdk 26`; não elevar sem justificar. applicationId provisório `br.app.king.plateoff`; definitivo só após aprovação (não muda depois de publicado).
- Não incorporar modelos, datasets ou bibliotecas com licença incompatível com uso comercial em app fechado (AGPL, CC-NC, “research only”).
- Implementar incrementalmente, com build e testes a cada fase. Nunca usar detector fictício em produção. Não reportar testes não executados como aprovados.
- Registrar decisões e limitações em `README.md`, `docs/MODEL_CARD.md` e `THIRD_PARTY_NOTICES.md`.

## 3. Escopo funcional

| Recurso | Prioridade | Regra |
|---|---|---|
| Câmera integrada (foto) | P0 | Câmera traseira, captura, flash quando suportado, toque para focar, zoom por pinça |
| Importar imagem | P0 | Android Photo Picker; JPEG/PNG/WebP; HEIC quando decodificável |
| Detectar placas | P0 | Modelo local, múltiplas placas por imagem; tiling para placas pequenas se o baseline exigir |
| Editor manual | P0 | Criar, mover, redimensionar, rotacionar e excluir máscaras; funciona mesmo sem modelo |
| Estilos | P0 | Tarja opaca (padrão), pixelização e desfoque com intensidade mínima garantida |
| Revisão | P0 | Visualizar resultado final, ampliar e confirmar antes de exportar |
| Salvar / compartilhar | P0 | JPEG achatado, sem metadados, sem modificar original |
| Configurações | P0 | Idioma por app, estilo padrão, qualidade de exportação, privacidade, sobre |
| Lote | P1 | Várias fotos, fila sequencial, revisão individual |
| Logo da revenda | P1 | Logo local sobre fundo completamente opaco |
| Premium | P1 | Compra única, após validação do núcleo |
| **Vídeo** (gravar, rastrear, revisar, exportar) | **v1.1** | Ver seção 8; spike de viabilidade na fase 0 |

Fora de escopo: transmissão ao vivo, vídeos longos, 4K/HDR, OCR, consulta de placas, remoção de fundo, filtros, cadastro, sincronização, CRM, publicação automática, iOS, China continental. Roadmap futuro: ocultar rostos de pessoas no fundo.

## 4. Experiência e design

Minimalista, profissional, prioridade à fotografia. Marca provisória: grafite, branco e azul de ação. Material 3, dark/light do sistema, ícones com descrição de acessibilidade. Sem logotipo definitivo nesta etapa.

1. **Câmera (início):** abre direto na câmera quando houver permissão; captura grande, galeria, flash, configurações. Sem onboarding obrigatório. Permissão negada → oferecer galeria e atalho para as configurações do Android.
2. **Processamento:** indicador breve e cancelável; nunca bloquear a UI; preservar a foto em falhas recuperáveis.
3. **Editor:** foto em destaque, pan/zoom, máscaras já aplicadas, seleção, adicionar/remover, posição/tamanho/rotação, estilo, desfazer/refazer, comparar com original só com ação explícita (segurar).
4. **Exportação:** Salvar, Compartilhar, Nova foto. Nenhuma máscara → aviso, com opção de adicionar manualmente ou confirmar exportação sem máscaras.
5. **Configurações:** idioma, qualidade, estilo, privacidade, ajuda, sobre.

Ações principais com uma mão. Sem internet para abrir ou editar. Sem anúncios no MVP.

## 5. Arquitetura

- Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, StateFlow, Coroutines.
- CameraX (Preview + ImageCapture). Photo Picker (`PickVisualMedia`). MediaStore para exportação; `FileProvider` para compartilhar a cópia processada. ExifInterface para orientação. DataStore para preferências.
- LiteRT para inferência local, CPU como baseline; GPU/NNAPI só após benchmark e com fallback.
- Sem Room, sem DI framework, módulo único, separado por responsabilidade.
- Estado do editor serializável (sobrevive a morte de processo via `SavedStateHandle` + arquivo no cache privado).

```text
app/src/main/
  assets/models/            # modelo licenciado + metadados (hash, versão, licença)
  java/br/app/king/plateoff/
    core/geometry/          # máscaras, transformações, letterbox
    core/image/             # decode amostrado, EXIF, render
    core/detection/         # contrato, runtime LiteRT, pré/pós-processamento
    core/storage/           # cache privado, exportação, compartilhamento
    core/settings/          # DataStore
    feature/camera/
    feature/editor/
    feature/settings/
    ui/theme/
  res/values{,-pt,-es}/
```

Fluxo: CameraX / Photo Picker → cópia no cache privado → bitmap orientado e amostrado → detector → máscaras normalizadas → editor → render final na resolução de saída → MediaStore / compartilhamento.

### Contratos

```kotlin
// Coordenadas relativas à imagem APÓS correção EXIF.
// Centro e tamanho normalizados (w relativo à largura, h relativo à altura).
// A rotação é aplicada no espaço de pixels, em torno do centro — nunca no espaço normalizado.
data class PlateMask(
    val id: String,
    val cx: Float, val cy: Float,
    val w: Float, val h: Float,
    val rotationDegrees: Float = 0f,
    val style: MaskStyle = MaskStyle.SOLID,
    val source: MaskSource,        // AUTO ou MANUAL
)
enum class MaskStyle { SOLID, PIXELATE, BLUR }

sealed interface DetectionResult {
    data class Success(val plates: List<PlateDetection>) : DetectionResult  // lista vazia = nenhuma placa
    data object ModelUnavailable : DetectionResult
    data class Failure(val cause: Throwable) : DetectionResult
}
interface PlateDetector : AutoCloseable {
    suspend fun detect(image: Bitmap): DetectionResult
}
```

Não chamar inferência em recomposição. Fechar recursos nativos.

## 6. Detecção de placas — fase técnica bloqueadora

### 6.1. Modelo: treino próprio com licença limpa

- **Dataset base:** Open Images V7, classe *Vehicle registration plate* (anotações CC BY 4.0; imagens com licença CC BY 2.0 declarada por item — conferir e registrar atribuição). Complementar com fotos brasileiras (antigas e Mercosul) com direito de uso documentado. Avaliar datasets adicionais só com licença comercial explícita.
- **Arquiteturas candidatas (Apache-2.0):** YOLOX-nano/tiny, NanoDet-Plus, EfficientDet-Lite0/1 (MediaPipe Model Maker exporta `.tflite` com metadados). Evitar pesos e código Ultralytics (AGPL-3.0) salvo compra de licença Enterprise.
- **Treino fora do app** (notebook/script reproduzível em `ml/`), com split treino/validação/teste sem duplicatas e registro de hash do dataset.
- Classe única `license_plate`, sem OCR.
- Entregável: `.tflite` (FP16 e INT8 se não degradar recall), `docs/MODEL_CARD.md` com origem, licenças, métricas e limitações.

### 6.2. Pipeline

- Entrada 640×640 como hipótese; letterbox preservando proporção; registrar escala/padding e inverter na saída.
- Normalização, ordem de canais e tipo de tensor conforme o modelo; NMS quando o modelo não o embutir.
- Threshold e IoU ajustados no conjunto de validação (hipótese 0,35 / 0,45).
- Expandir máscaras 10–15% por dimensão, limitar às bordas. Cobertura completa acima de estética.
- **Placas pequenas:** fotos de 12 MP reduzidas a 640 deixam placas com poucos pixels. Medir o baseline cedo; se o recall cair em placas < 2% da largura, aplicar segunda passada por tiles sobrepostos (ex.: 2×2 + imagem inteira) e fundir com NMS.
- Modelo embutido no APK/AAB, funciona offline no primeiro uso.
- Nenhuma placa → não inventar máscara; oferecer seleção manual. Falha de inferência → informar e manter editor manual.

### 6.3. Validação

Conjunto independente, com direitos de uso, sem sobreposição com treino: Brasil (antigo/Mercosul) com peso maior; EUA/Canadá, Europa, México/América Latina como grupos secundários; demais regiões conforme amostras. Incluir dianteira/traseira, motos, inclinação, reflexo, noite, baixa resolução, veículos sem placa e múltiplos veículos.

- Meta inicial: ≥300 imagens Brasil + ≥50 por grupo secundário.
- Métricas: recall por placa, precisão, recall por região, % de fotos com **todas** as placas cobertas, cobertura da área anotada pela máscara final (meta ≥99% por placa), falsos positivos.
- Metas de lançamento: recall ≥95% no conjunto Brasil de anúncios; ≥90% por grupo secundário com amostra suficiente. Não atingiu → melhorar modelo ou restringir marketing. Metas não são resultados.

## 7. Tratamento e privacidade da imagem

- Tarja sólida opaca é o padrão. Pixelização: bloco com no mínimo 1/5 da altura da placa (no máximo ~5 blocos na vertical). Desfoque: raio mínimo proporcional à altura da placa, aplicado sobre versão reduzida e reescalada. Não prometer anonimização irreversível com pixelização/desfoque.
- Preview usa imagem reduzida; render final na resolução de saída, com as mesmas coordenadas normalizadas. Máscaras sobrepostas não revelam pixels originais.
- Exportar JPEG achatado gerado a partir do bitmap (sem copiar EXIF/GPS/thumbnail). Orientação corrigida nos pixels antes de codificar.
- Nunca sobrescrever original. Nome neutro (`PlateOff_yyyyMMdd_HHmmss.jpg`). Capturas da câmera ficam só no cache privado; limpar ao concluir/cancelar e na inicialização (arquivos antigos).
- Compartilhar somente a cópia processada via `content://` (FileProvider) com permissão temporária de leitura.
- Decodificação amostrada contra OOM. Exportação padrão: lado maior até 4096 px, JPEG 92, sem upscale; avisar quando reduzir.
- Nenhuma imagem, máscara, nome de arquivo, EXIF ou URI sai do aparelho. Sem permissão de localização ou de acesso amplo à galeria.
- Antes de exportar: “Confira se todas as placas estão ocultas.”

## 8. Vídeo — v1.1 do app (spike na fase 0)

Planejado para depois da validação do MVP de fotos. Na fase 0, só o **spike**: gravar 10–15 s com CameraX, detectar a cada frame offline, aplicar tarja com Media3 Transformer (efeito GL por timestamp) e exportar MP4 em aparelho físico; medir tempo, memória e temperatura. Objetivo: provar viabilidade, não entregar a feature.

Decisões para a v1.1, já registradas:

- Processamento pós-captura no aparelho; bruto só no armazenamento privado; nunca oferecer o bruto como resultado.
- 720p/30 fps SDR, até 60 s; áudio desligado por padrão (`RECORD_AUDIO` só se ativado).
- Timeline por **tracks com keyframes**, indexada por PTS real (taxa variável), não uma máscara por frame:

```kotlin
data class MaskKeyframe(val ptsUs: Long, val cx: Float, val cy: Float, val w: Float, val h: Float, val rotationDegrees: Float)
data class PlateTrack(val id: Long, val keyframes: List<MaskKeyframe>, val style: MaskStyle, val state: TrackState)
enum class TrackState { DETECTED, MANUAL, UNCERTAIN }
```

- **Dilatação temporal:** estender cada track alguns frames antes da primeira e depois da última detecção, e expandir a caixa em movimento rápido. Barato e cobre falhas de entrada/saída do quadro.
- Rastreamento IoU + movimento (Kalman simples); redetecção em perda; passada bidirecional; intervalos incertos sinalizados para revisão.
- Revisão no ExoPlayer, correção manual por keyframes, reexportação. Meta: recall ≥99% por placa-frame no corpus anotado (≥30 clipes licenciados).
- Prévia ao vivo (CameraX `OverlayEffect`) fica para depois e nunca substitui a validação pós-gravação.

## 9. Internacionalização

Lançamento: **en (fallback, `values`)**, **pt-BR (`values-pt`, cobre também pt-PT/AO/MZ)**, **es (`values-es`)**. Não usar `values-pt-rBR` com `localeFilters += "pt"`: o filtro descarta a pasta regional (bug encontrado e coberto por `LocaleResourcesTest`). Depois da validação: hi, id (`values-in`), de, fr, it, tr, vi. Segunda fase: ar, ja, ko, ru, th, zh.

- Todo texto em `strings.xml` desde o primeiro commit (erros, acessibilidade, avisos); plurals e placeholders indexados.
- Idioma do sistema por padrão; seletor por app (`AppCompatDelegate.setApplicationLocales` / `locales_config.xml`).
- Layout flexível, `start/end`, fonte escalável; testar `en-XA`, `ar-XB`, 320 dp e fonte 200%.
- Loja: título pt-BR `PlateOff: Ocultar Placas`; en `PlateOff: License Plate Blur` (validar limites e marca).

## 10. Monetização — pós-MVP

MVP gratuito, sem anúncios, para validar uso. Depois: **Premium** em compra única não consumível (lote, logo da revenda, eventualmente vídeo longo), preço localizado via Billing, nunca fixo na UI; faixa de teste no Brasil R$ 19,90–39,90. Billing: consultar compras, tratar pendentes, reconhecer, restaurar, cache de entitlement offline; documentar limitação sem backend. AdMob só se os dados justificarem, e nunca em câmera, editor, processamento ou antes de salvar.

## 11. Critérios de aceite (MVP de fotos)

| Área | Aceite |
|---|---|
| Offline | Instalação com modelo incluído; câmera, galeria, detecção, editor e salvar em modo avião, inclusive primeiro uso |
| Câmera | Captura, permissão negada, orientação, retorno do background, falha de câmera |
| Detecção | Múltiplas placas, ausência e erro tratados; relatório por região (seção 6.3) |
| Editor | Criar/mover/redimensionar/rotacionar/remover, undo/redo, zoom sem deslocar máscaras, estado sobrevive a rotação e morte de processo |
| Exportação | JPEG decodificável, orientação correta, máscaras achatadas, sem EXIF/GPS/thumbnail, original intacto, URI compartilhada correta |
| Memória | Sem OOM com fotos de 50 MP de teste |
| Performance | P90 ≤2 s de inferência e ≤4 s de captura até editor no aparelho de referência (definir modelo concreto, ex.: Galaxy A3x) |
| Layout | pt-BR/en/es sem truncamento; 320 dp; fonte 200% |
| Privacidade | Nenhum tráfego de rede em teste; temporários limpos |

Testes unitários: geometria de máscaras (rotação em pixels, clamp, conversões), EXIF (inclusive espelhado), letterbox/inversão, NMS, tiling, estado do editor/undo, pixelização/desfoque mínimos. Instrumentados: captura/importação, permissão, exportação, rotação, morte de processo, locales, modo avião, imagem inválida. Aparelhos físicos de entrada e intermediário; emulador não comprova desempenho. Sem fotos privadas em fixtures.

## 12. Ordem de implementação

0. **Spikes (bloqueadores):** (a) treinar baseline com Open Images + arquitetura Apache, exportar `.tflite`, medir recall/latência em aparelho; (b) spike curto de vídeo para provar viabilidade.
1. **Fundação:** projeto Kotlin/Compose, tema, navegação, strings pt-BR/en/es, geometria + testes. *(scaffold inicial entregue)*
2. **Fluxo vertical sem modelo:** câmera / Photo Picker → editor manual → tarja → exportação e compartilhamento reais, offline.
3. **Integração do detector** + tiling se necessário.
4. **Editor completo:** rotação, pixelização/desfoque, undo/redo, acessibilidade, persistência de estado.
5. **Robustez:** benchmark regional, memória, privacidade, aparelhos.
6. **Teste fechado no Brasil.** Conta pessoal na Play Console exige teste fechado com testadores mínimos por período mínimo antes da produção (conferir regra vigente; em 2024–2025: 12 testadores por 14 dias).
7. **Publicação:** nome, avisos, Data Safety (“nenhum dado coletado” só enquanto não houver SDKs), política de privacidade, loja em 3 idiomas, AAB assinado.
8. **Pós-validação:** vídeo (v1.1), demais idiomas, Premium, lote, logo.

## 13. Entregáveis

- Código, Gradle Wrapper, instruções de build.
- Modelo + metadados (hash, versão, licença, processo de treino/conversão reproduzível) ou documentação explícita do bloqueio.
- `README.md`, `docs/MODEL_CARD.md`, `THIRD_PARTY_NOTICES.md`, relatório de testes.
- APK debug; AAB release na publicação (chaves fora do repositório).
- Pendências e comandos executados, separando testado, não testado e bloqueado.

## 14. Ambiente de desenvolvimento

- JDK 17 para o Gradle (`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`); o JDK padrão do sistema (25) não é suportado pelo AGP.
- `local.properties` com `sdk.dir=/home/marco/Android/Sdk`; adicionar `platform-tools` ao `PATH` para usar `adb`.

## 15. Referências

- CameraX: https://developer.android.com/media/camera/camerax/architecture
- Captura: https://developer.android.com/media/camera/camerax/take-photo
- Photo Picker: https://developer.android.com/training/data-storage/shared/photo-picker
- MediaStore: https://developer.android.com/training/data-storage/shared/media
- LiteRT Android: https://ai.google.dev/edge/litert/android
- MediaPipe Model Maker (object detector): https://ai.google.dev/edge/mediapipe/solutions/customization/object_detector
- Open Images V7: https://storage.googleapis.com/openimages/web/index.html
- YOLOX: https://github.com/Megvii-BaseDetection/YOLOX
- NanoDet: https://github.com/RangiLyu/nanodet
- Media3 Transformer (v1.1): https://developer.android.com/media/media3/transformer
- Idioma por app: https://developer.android.com/guide/topics/resources/app-languages
- Pseudolocales: https://developer.android.com/guide/topics/resources/pseudolocales
- Billing (pós-MVP): https://developer.android.com/google/play/billing/integrate

**Decisões abertas:** nome/applicationId definitivos, arquitetura final do modelo, aparelho de referência, identidade visual, preço, data de lançamento. Valores numéricos são hipóteses de engenharia, não resultados.
