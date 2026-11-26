# PlateOff — Plano de implementação do MVP Android

**Produto:** King Apps  
**Nome de trabalho:** PlateOff (validar disponibilidade antes da publicação)  
**Distribuição:** Google Play, lançamento global com validação inicial no Brasil  
**Versão:** 1.1 — MVP com foto e vídeo

## 1. Missão do produto

Criar uma câmera inteligente para fotografar e filmar veículos destinados a anúncios, ocultando automaticamente as placas antes de salvar ou compartilhar fotos e vídeos. A experiência deve ser simples: **fotografe ou grave → revise → salve ou compartilhe**.

Público: vendedores particulares, lojistas, revendedores, fotógrafos automotivos e pessoas que desejam publicar fotos de veículos com privacidade. Não integrar marketplaces; usar o compartilhamento nativo do Android.

O núcleo deve funcionar em modo avião, sem cadastro, backend, OCR, reconhecimento de caracteres, chamadas a modelos remotos ou upload de fotos ou vídeos. Publicidade e compras são serviços online opcionais, nunca dependências do editor.

## 2. Regras para o agente

- Inspecionar o repositório, AGENTS.md, configurações e padrões existentes antes de modificar arquivos. Se for novo, criar projeto Android nativo enxuto.
- Não criar backend, Firebase, autenticação, banco remoto, serviço de IA externo ou microserviços.
- Usar versões estáveis e compatíveis das dependências; fixar versões no catálogo Gradle. Consultar requisitos vigentes da Play Console para target SDK e Billing no momento da publicação.
- Propor `minSdk 26` como ponto de partida; revisar com base no modelo e nas dependências. Não elevar sem justificar. Usar namespace/applicationId definitivo somente após aprovação; sugestão provisória `br.app.king.plateoff`.
- Não integrar modelos, datasets ou bibliotecas com licença comercial incompatível. Não assumir que um modelo público é redistribuível.
- Implementar incrementalmente, com build e testes a cada fase. Não usar um detector fictício como funcionalidade de produção. Não reportar testes não executados como aprovados.
- Registrar decisões e limitações em `README.md`, `docs/MODEL_CARD.md` e `THIRD_PARTY_NOTICES.md`.

## 3. Escopo funcional

| Recurso | Prioridade | Regra |
|---|---|---|
| Câmera integrada | P0 | Câmera traseira, captura, flash quando suportado, foco e zoom básicos |
| Gravação de vídeo | P0 | CameraX, câmera traseira, até 60 s inicialmente, HD ou Full HD conforme aparelho; áudio opcional |
| Ocultação em vídeo | P0 | Detecção local e rastreamento temporal de múltiplas placas; máscaras incorporadas no MP4 final |
| Revisão de vídeo | P0 | Reprodução protegida, linha do tempo, ajuste manual de máscaras por intervalo e nova exportação |
| Importar vídeo | P1 | Photo Picker; mesma pipeline e limites da gravação |
| Prévia protegida ao vivo | P1 | Detectar/mostrar máscaras durante gravação se o aparelho permitir; não substitui validação pós-gravação |
| Importar imagem | P0 | Android Photo Picker, JPEG/PNG e HEIC quando decodificável |
| Detectar placas automaticamente | P0 | Modelo local, múltiplas placas por imagem |
| Editor manual | P0 | Criar, mover, redimensionar e excluir máscaras; suportar placas inclinadas com ajuste de rotação |
| Estilos de ocultação | P0 | Tarja opaca padrão, pixelização e desfoque com intensidade adequada |
| Revisão | P0 | Visualizar imagem final, ampliar e verificar todas as placas antes de exportar |
| Salvar / compartilhar | P0 | JPEG com máscaras incorporadas, sem modificar original |
| Configurações | P0 | Idioma do sistema, estilo padrão, qualidade de exportação |
| Lote | P1 | Selecionar várias fotos, processar em fila, revisar individualmente antes de exportar |
| Logo da revenda na placa | P1 | Importar logo local; aplicar sobre fundo completamente opaco |
| Premium / AdMob | P1 | Compra única e anúncios discretos, após validação do núcleo |

P0 = núcleo obrigatório; P1 = complemento comercial planejado para o lançamento, se o núcleo estiver estável. Não atrasar validação técnica por P1.

Fora de escopo: transmissão ao vivo, vídeos longos, 4K/HDR, edição audiovisual avançada, garantia de ocultação em tempo real sem revisão, OCR, consulta de placas, remoção de fundo, filtros avançados, cadastro, sincronização, CRM, publicação automática, iOS e lojas da China continental.

## 4. Experiência e design

Visual minimalista, profissional, com prioridade absoluta à fotografia. Marca provisória: fundo grafite, branco e azul como cor de ação; validar contraste e identidade depois. Material 3, dark/light conforme sistema, ícones reconhecíveis com descrição de acessibilidade. Não criar logotipo definitivo nesta etapa.

### Telas

1. **Início/câmera:** abrir diretamente na câmera quando houver permissão; seletor Foto/Vídeo, botão grande de captura/gravação, galeria, flash, configurações; modo vídeo com cronômetro, indicador de gravação e microfone opcional. Sem onboarding obrigatório. Se permissão negada, oferecer galeria e acesso às configurações do Android quando necessário.
2. **Processamento:** indicador breve e cancelável; nunca bloquear a UI. Preservar a foto durante falhas recuperáveis.
3. **Editor:** foto em destaque, pan/zoom, máscaras já aplicadas, seleção de máscara, adicionar/remover, ajustar posição/tamanho/rotação, alternar estilo, desfazer/refazer e comparar com original mediante ação explícita. Não deixar o original visível por padrão.
4. **Exportação:** ações Salvar, Compartilhar e Nova foto. Se nenhuma máscara for encontrada, exibir aviso e permitir ajuste manual ou confirmação explícita de exportação sem máscaras.
5. **Configurações:** idioma, qualidade, estilo, privacidade, ajuda, sobre, restaurar compras quando implementado.
6. **Lote (P1):** miniaturas protegidas quando possível, estado por foto, revisão individual e exportação somente das imagens aprovadas. Cancelamento preserva resultados já concluídos.

7. **Vídeo:** gravar → encerrar → analisar e rastrear placas → revisar reprodução protegida → corrigir trechos necessários → salvar MP4 ou compartilhar. Exibir progresso e opção de cancelar; nunca oferecer o vídeo bruto como resultado protegido. Ver seção 7.1.

Ações principais acessíveis com uma mão. Sem anúncios na câmera, na revisão, durante o processamento ou antes de salvar uma imagem. Não exigir internet para abrir o app ou editar fotos.

## 5. Arquitetura

- Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, StateFlow, Coroutines.
- CameraX (Preview + ImageCapture ou VideoCapture/Recorder conforme modo); ImageAnalysis opcional para prévia de vídeo, sem acoplar a taxa de captura à inferência.
- Media3 Transformer para exportação com efeito de máscara por timestamp, ExoPlayer para revisão, MediaCodec/MediaExtractor para análise sequencial de frames quando necessário; GPU/OpenGL para composição, sem exigir GPU para inferência. Validar compatibilidade real antes de escolher implementação final.
- LiteRT para inferência local, com runtime compatível com o modelo escolhido; CPU como baseline, aceleradores opcionais somente após benchmark e fallback.
- Android Photo Picker para importação; MediaStore para exportação e compartilhamento via URI de conteúdo com permissões temporárias. ExifInterface para orientação. DataStore para preferências simples.
- Sem Room no MVP, a menos que persistência de sessões seja de fato necessária; não armazenar histórico de imagens por padrão.
- Projeto de módulo único inicialmente, com separação por responsabilidade; evitar arquitetura excessiva, DI complexa e abstrações sem uso.

```text
app/src/main/
  assets/models/                 # modelo licenciado, versão e metadados
  java/.../
    core/image/                  # decode, EXIF, coordenadas, render
    core/detection/              # contrato, runtime, preprocess e postprocess
    core/video/                  # decoder, timestamps, tracking, masks, encoder
    feature/video/               # gravação, análise, revisão e exportação
    core/storage/                # importação, temporários e exportação
    core/settings/               # DataStore
    feature/camera/
    feature/editor/
    feature/batch/               # P1
    feature/settings/
    feature/premium/             # P1
    ui/theme/
  res/values*/                   # traduções
```

Fluxo: CameraX / Photo Picker → imagem orientada → preprocess do detector → inferência → pós-processamento → máscaras normalizadas → editor → render final em resolução de saída → MediaStore / compartilhamento.

Contratos sugeridos (ajustar ao projeto):

```kotlin
data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)
data class PlateDetection(val bounds: NormalizedRect, val confidence: Float)
enum class MaskStyle { SOLID, PIXELATE, BLUR }
data class PlateMask(val id: String, val bounds: NormalizedRect, val rotationDegrees: Float, val style: MaskStyle)
interface PlateDetector {
    suspend fun detect(image: Bitmap): List<PlateDetection>
}
```

Coordenadas normalizadas referem-se à imagem após correção EXIF, não à tela nem ao tensor. `detect` deve distinguir erro de inferência de resultado vazio, via exceção tipada ou resultado explícito. Não chamar inferência dentro de recomposição. Fechar recursos nativos corretamente.

## 6. Detecção de placas — primeira fase técnica

### 6.1. Escolha do modelo

A tarefa é detectar uma única classe (`license_plate`), sem OCR. Avaliar modelos leves de detecção de objetos (por exemplo, arquiteturas nano/tiny) convertíveis para `.tflite`. Não fixar YOLO ou um peso específico antes de auditar licenças, origem do dataset, desempenho e compatibilidade com runtime Android.

Investigar como pontos de partida o modelo brasileiro `felipedutrain/placa-br-yolov11` e o `qualcomm/License-Plates-Detector-Model` (treinado com dados de placas dos Emirados Árabes Unidos). Nenhum deles está aprovado para distribuição nem representa por si só um detector global. Verificar licença de código, pesos, dados de treino, atribuições e eventuais obrigações de redistribuição. Atenção a AGPL e licenças comerciais de frameworks. Se não houver candidato aceitável, usar arquitetura/dataset com direitos comerciais claros e treinar fora do app; apresentar o bloqueio e a alternativa antes de incorporar pesos.

### 6.2. Pipeline

- Começar com entrada 640×640 como hipótese, respeitando o contrato real do modelo. Comparar resoluções menores se necessário.
- Corrigir EXIF e preservar proporção com letterbox; registrar escala/padding e inverter na saída.
- Aplicar normalização, ordem de canais e tipos de tensor conforme o modelo; decodificar saídas e fazer NMS somente se necessário.
- Ajustar threshold e NMS com conjunto de validação. Como hipótese, confiança 0,35 e IoU 0,45, nunca constantes finais sem avaliação.
- Expandir máscaras em aproximadamente 10–15% por dimensão como margem inicial, limitar aos bordos e permitir ajuste. Preferir cobertura completa a precisão visual excessiva.
- Quando necessário, testar uma segunda passagem por regiões em fotos com placas pequenas; não implementar até medir o baseline.
- Manter modelo incluído no app para funcionar no primeiro uso offline. Medir FP16/INT8 quando possível, sem degradar cobertura. Não usar download obrigatório.
- Se nenhuma placa for localizada, não inventar uma máscara; oferecer seleção manual. Se inferência falhar, informar erro e manter editor manual utilizável.

### 6.3. Validação internacional

Criar conjunto independente de fotos com direitos de uso, separado do treino e sem duplicatas: Brasil antigo/Mercosul, EUA/Canadá, Europa, México e América Latina, Índia, Indonésia, Turquia e Vietnã. Incluir placas dianteiras e traseiras, formatos quadrados/compridos, motocicletas, placas inclinadas, reflexos, fotos noturnas, baixa resolução, veículos sem placa e múltiplos veículos. Países adicionais podem entrar conforme amostras disponíveis.

Meta inicial proposta: ao menos 500 imagens, idealmente 50 por grupo regional prioritário; expandir grupos com baixa cobertura. Medir recall por placa, precisão, recall por região e porcentagem de fotos em que **todas** as placas foram cobertas; medir cobertura da região anotada pela máscara final (meta 99% ou superior por placa). Relatar IoU e falsos positivos também. Usar revisão humana em placas inclinadas e casos duvidosos. Não anunciar garantia de detecção perfeita.

Metas propostas de lançamento: recall ≥95% no conjunto de fotos de anúncios, ≥90% em cada grupo regional com amostra suficiente, cobertura completa de caracteres visualmente verificada em todos os casos aprovados. Caso não atinja, documentar limitações, melhorar modelo ou restringir afirmações de marketing; não apresentar metas como resultados medidos.

## 7. Tratamento e privacidade da imagem

- Máscara sólida opaca é padrão por oferecer cobertura mais confiável. Pixelização/desfoque fortes são opções visuais, mas não prometer anonimização irreversível. Logo personalizado sempre sobre fundo opaco.
- Processar miniaturas para preview e renderizar máscaras novamente na resolução de saída, usando as mesmas coordenadas. Garantir alinhamento em rotação, zoom, crop e proporções diferentes. Máscaras sobrepostas não devem revelar pixels originais.
- Exportar imagem achatada (JPEG), sem camada reversível, sem thumbnail EXIF original e sem copiar metadados de localização, câmera ou identificadores. Corrigir orientação antes de codificar.
- Nunca sobrescrever foto original. Nome de saída neutro, sem caracteres reconhecidos da placa. Evitar escrever captura original na galeria; guardar temporários apenas no cache privado e limpar ao concluir/cancelar, com limpeza de arquivos antigos.
- Compartilhar exclusivamente o arquivo processado, via `content://`; remover acesso temporário quando apropriado. Não compartilhar URI de origem por engano.
- Usar dimensões e amostragem para evitar OOM. Proposta: exportação padrão com lado maior até 4096 px, JPEG qualidade 92, sem upscale. Informar usuário se reduzir resolução; permitir tamanho original quando seguro e suportado. Processar lote sequencialmente com limite inicial sugerido de 20 fotos.
- Não enviar imagens, máscaras, nomes de arquivos, EXIF ou URIs para analytics, crash reporting ou SDK de publicidade. Não solicitar permissão de localização ou acesso amplo à galeria. Não afirmar que app inteiro não coleta dados quando SDKs de anúncios estiverem ativos.
- Exibir revisão explícita antes de exportar: “Confira se todas as placas estão ocultas.” A ferramenta é assistiva; o usuário pode adicionar áreas omitidas.

## 7.1. Vídeo — gravação com ocultação automática (P0)

### Experiência e limites iniciais

- Selecionar Vídeo na câmera, iniciar/parar gravação, mostrar duração e espaço disponível. Gravar inicialmente em 720p/30 fps SDR, oferecer 1080p/30 fps se suportado e aprovado em benchmark; limite inicial proposto de 60 segundos. Não exigir microfone: áudio desligado por padrão, solicitar RECORD_AUDIO somente se ativado. Preservar áudio quando solicitado, permitir exportação sem áudio.
- O arquivo gravado bruto fica exclusivamente em armazenamento privado do app, não na galeria. Ao terminar, processar localmente, com progresso por fase, cancelamento e mensagens de erro. Exibir resultado protegido para revisão antes de salvar/compartilhar; não confundir prévia com proteção efetiva do arquivo.
- A placa deve permanecer ocultada enquanto a câmera ou veículo se move, incluindo múltiplas placas. Oferecer tarja sólida como padrão, desfoque forte e pixelização quando validados para vídeo. Se os efeitos alternativos não estiverem estáveis, entregar tarja sólida primeiro e registrar a pendência.
- Reprodução com timeline, play/pause, navegação por trechos, avisos em intervalos de baixa confiança, adição e ajuste de máscara manual por keyframes (posição/tamanho; interpolação conservadora), máscara estática por intervalo para contingência. Permitir revisar novamente após correção. Se necessário, reexportar; não guardar um projeto complexo no MVP.
- Importação de vídeo (P1) reutiliza a mesma pipeline; limitar tamanho/duração antes do processamento, rejeitar formatos incompatíveis com mensagem clara. Não implementar corte, música, filtros ou montagem de múltiplos clipes inicialmente.

### Pipeline recomendado: processamento após a captura, no dispositivo

1. CameraX `VideoCapture<Recorder>` registra MP4 temporário privado. Validar evento de finalização antes de ler o arquivo; tratar interrupção, pouco espaço e falha de câmera.
2. Decodificar sequencialmente os frames, preservando PTS em microssegundos e orientação/crop efetivos; evitar manter vídeo inteiro ou bitmaps de todos os frames em RAM. Usar MediaCodec/MediaExtractor ou integração equivalente validada com Media3. Para análise, reduzir resolução respeitando proporção e mapear resultados à imagem de saída.
3. Reutilizar `PlateDetector` local. Baseline de qualidade: inferência em todos os frames durante o processamento offline. Para aparelhos lentos, testar detecção periódica (hipótese de 5–10 Hz) combinada com rastreamento nos demais frames (IoU + movimento, Kalman ou fluxo óptico leve). Só aceitar otimização se a cobertura temporal não piorar de forma relevante. Nunca aplicar a última caixa indefinidamente ou assumir que interpolar dois pontos garante cobertura.
4. Atribuir ID temporal a cada placa, detectar novas entradas e saídas, tratar oclusão, mudanças bruscas de cena, placas pequenas e movimentos rápidos. Redetectar em perda de rastreamento; usar passada bidirecional/expansão conservadora quando necessário. Identificar frames ou intervalos duvidosos, distinguir falha de inferência de ausência de placa e não encerrar processamento como sucesso silencioso.
5. Gerar timeline de máscaras indexada por PTS real, incluindo rotação e mapeamento normalizado; não indexar exclusivamente por número de frame (vídeos podem ter taxa variável). Registrar intervalos incertos para revisão e permitir intervenção manual.
6. Renderizar máscaras em cada frame de saída, usando efeito GL dependente do timestamp no Media3 Transformer ou pipeline MediaCodec + OpenGL + MediaMuxer se o spike comprovar necessidade. Codificar MP4 H.264/AVC + AAC quando áudio ativo, sem trilhas de vídeo originais, máscaras reversíveis, GPS ou thumbnails não protegidas; manter sincronia A/V e orientação correta. Não redimensionar acima da origem.
7. Gerar prévia protegida e revisar no ExoPlayer. Bloquear publicação de exportação com falha técnica ou intervalos pendentes de resolução; permitir correção, reanálise ou confirmação explícita de ausência de placa em intervalos sinalizados. Avisar que nenhuma detecção automática é infalível; placa nunca detectada pode não gerar alerta. Só publicar o arquivo final aprovado via MediaStore/URI compartilhável.
8. Liberar decoder/encoder/surfaces, apagar bruto e intermediários após conclusão/cancelamento ou abandono; prever limpeza no próximo início após crash. Manter original importado intacto. Nenhum vídeo ou frame enviado a serviços externos.

### Prévia em tempo real (P1, não requisito de desempenho do P0)

Investigar CameraX `ImageAnalysis` + `CameraEffect`/`OverlayEffect` ou `SurfaceProcessor` para acompanhar placas na prévia e, se comprovadamente estável, aplicar efeitos à gravação. Sincronizar resultados por timestamp e evitar máscaras deslocadas por latência. Uma camada Compose sobre a câmera não altera os pixels do vídeo gravado. Não prometer ocultação perfeita ao vivo; manter a validação pós-gravação e o caminho offline em aparelhos incompatíveis. Não criar duas pipelines complexas antes do spike.

### Contratos sugeridos

```kotlin
data class TimedPlateMask(
    val presentationTimeUs: Long,
    val trackId: Long,
    val bounds: NormalizedRect,
    val style: MaskStyle
)
// Timeline deve distinguir ausência confirmada, detecção válida e intervalo incerto.
// VideoAnalyzer e VideoExporter expõem progresso, cancelamento e erros tipados.
```

Separar análise temporal, correção manual e renderização; manter timeline compacta, buffers limitados e processamento cancelável. Não iniciar processamento em recomposição; executar fora da main thread, com ciclo de vida controlado. MVP em primeiro plano; se sair do app, pausar/cancelar com estado explícito, sem prometer execução em background. Avaliar serviço foreground somente se necessário e compatível com as regras Android.

### Spike e metas de qualidade do vídeo

- Antes de implementar todo editor, construir prova vertical: gravar clipe de 10–15 s, detectar/rastrear, renderizar e exportar MP4 protegido offline em aparelho físico. Testar 720p e 1080p; medir latência, tempo total, memória, temperatura, consumo de bateria, espaço e sincronia. Se necessário, reduzir resolução/limite de duração, nunca sacrificar silenciosamente a cobertura.
- Criar conjunto licenciado de pelo menos 30 clipes inicialmente, com anotações temporais, Brasil e padrões internacionais, veículos e câmera em movimento, aproximação, afastamento, entrada/saída do quadro, múltiplas placas, oclusão, reflexos, pouca luz, transições e rotação. Incluir negativos sem placas.
- Medir recall por placa-frame, proporção de frames com todas as placas cobertas, maior sequência de exposição e cobertura dos caracteres; verificar clipes exportados frame a frame no conjunto anotado. Meta inicial de recall ≥99% por placa-frame no corpus representativo, sem exposição de caracteres em clipes aprovados na validação manual; não equivale a garantia para qualquer vídeo. Tratar erros de cobertura como bloqueadores da qualidade, não esconder atrás de média alta.
- Meta provisória: processamento de clipe 720p/30 s em até 60 s em aparelho intermediário de referência (sem comprometer qualidade); medir antes de comprometer marketing. Testar aparelhos de entrada, aquecimento, cancelamento, interrupção, pouco armazenamento, áudio opcional, PTS variável e arquivos corrompidos. Se não atingir, reportar e propor limites compatíveis; não declarar MVP completo sem fluxo de gravação/exportação protegido validado.

## 8. Internacionalização

Distribuição global pela Google Play; validar primeiro no Brasil. Implementar os dez idiomas acordados antes da publicação:

| Idioma | Locale | Diretório Android |
|---|---|---|
| Inglês (fallback) | en | values |
| Português brasileiro | pt-BR | values-pt-rBR |
| Espanhol | es | values-es |
| Hindi | hi | values-hi |
| Indonésio | id | values-in (qualificador legado Android; validar locale moderno id) |
| Alemão | de | values-de |
| Francês | fr | values-fr |
| Italiano | it | values-it |
| Turco | tr | values-tr |
| Vietnamita | vi | values-vi |

Segunda fase: árabe, japonês, coreano, russo, tailandês e chinês simplificado/tradicional. Não desenvolver distribuição específica para China continental agora.

- Todo texto em recursos `strings.xml`, incluindo mensagens de erro, acessibilidade, avisos e descrições; usar plurals/placeholders com índices e formatos locais.
- Idioma do sistema por padrão; oferecer seleção por app via API Android compatível, usando AndroidX quando necessário. Declarar locales suportados e manter fallback inglês completo.
- Não usar tamanhos fixos de botão ou caixas de texto que causem truncamento; usar largura flexível, quebra de linha, tamanho de fonte escalável e rolagem. Usar `start/end` em vez de `left/right` para preparar RTL, embora árabe esteja fora do lançamento.
- Testar `en-XA` (expansão de texto), `ar-XB` (pseudo-RTL), alemão, hindi e vietnamita, telas pequenas, landscape e escala de fonte 200%. Conferir fontes fallback e diacríticos. Testar as traduções com falantes nativos/revisores quando possível; não publicar textos não revisados como se estivessem validados.
- Traduzir também título, descrição breve, descrição completa e screenshots da loja. Título brasileiro provisório: `PlateOff: Ocultar Placas`; inglês: `PlateOff: License Plate Blur`. Validar disponibilidade da marca e limites da loja antes da publicação.

## 9. Monetização — P1

**Grátis:** captura/importação, detecção, correção manual, três estilos e exportação individual de fotos e vídeos curtos, sem marca d'água obrigatória. Vídeo básico não será exclusivamente Premium; limites maiores e personalização de vídeo podem ser avaliados após validar desempenho e demanda. **Premium:** remover anúncios, processamento em lote e personalização de placa com logo/texto. Compra única não consumível, sem assinatura; faixa inicial proposta no Brasil R$ 19,90–39,90 para teste, não preço final. Obter preço localizado via Billing; nunca fixar preço na UI.

AdMob: anúncios discretos em superfícies secundárias, sem bloquear fluxo principal; usar IDs de teste no desenvolvimento. Configurar consentimento (UMP) conforme regiões/políticas aplicáveis, opções de privacidade, política de privacidade e Data Safety coerentes com SDKs efetivamente usados. Sem consentimento necessário ou rede indisponível, editor continua funcionando.

Play Billing: consultar compras existentes, tratar pendentes/canceladas, restaurar entitlement, reconhecer compra confirmada e não consumir produto não consumível. Não desbloquear por simples flag local não verificada. Sem backend próprio, a verificação e reconciliação são menos robustas contra fraude/reembolso; documentar essa limitação, usar verificação disponível no cliente, cache de entitlement confirmado para uso offline e sincronização quando possível. Não colocar credenciais de servidor no app. Considerar backend apenas se o risco justificar e após aprovação.

## 10. Critérios de aceite e testes

| Área | Aceite |
|---|---|
| Offline | Instalação com modelo incluído; câmera, galeria local, detecção, editor, vídeo e salvar funcionam em modo avião, inclusive primeiro uso |
| Vídeo | Gravar, parar, processar offline, revisar e exportar MP4 com máscaras gravadas nos pixels, rastreamento de múltiplas placas, orientação e áudio corretos; validar frames exportados e correção manual |
| Segurança de vídeo | Bruto privado, nenhuma exportação bruta acidental, falhas/intervalos incertos sinalizados, limpeza de temporários, cancelamento e falta de espaço tratados |
| Câmera | Permitir captura, lidar com permissão negada, orientação, retorno do background e falha da câmera |
| Detecção | Múltiplas placas, ausência de placa e erros tratados; relatório por região e métricas do item 6 |
| Editor | Criar/mover/redimensionar/rotacionar/remover máscara, undo/redo; zoom sem deslocamento das máscaras |
| Exportação | JPEG decodificável, orientação correta, máscaras achatadas, sem EXIF GPS/thumbnail original, original intacto e URI compartilhada correta |
| Memória | Sem OOM com fotos grandes de teste; lote sequencial não acumula bitmaps completos; vídeo usa buffers limitados |
| Performance | Meta inicial P90 ≤2 s de inferência e ≤4 s de captura até editor em aparelho intermediário de referência; medir e documentar hardware, resolução e runtime |
| Layout | Dez idiomas sem truncamento em ações essenciais; testes em tela de 320 dp e fonte 200% |
| Privacidade | Nenhum upload de foto; verificar tráfego em teste e limpar temporários; SDKs opcionais não acessam arquivos |
| Premium | Compra, pendência, cancelamento, restauração, entitlement offline e anúncios de teste validados quando P1 estiver ativo |

Testes unitários: timeline por PTS, interpolação, associação de tracks, perda de rastreamento, transformações EXIF (incluindo espelhadas), letterbox/inversão, clamp, NMS quando aplicável, máscaras e mapeamento de coordenadas, lógica de exportação e estado do editor. Testes instrumentados: fluxo de captura/importação, gravação e exportação de vídeo, permissão, revisão, exportação, rotação de tela, morte/recriação do processo, fontes/locales, modo avião, pouco armazenamento, imagens inválidas. Usar aparelhos físicos de entrada e intermediários; emulador não comprova desempenho de câmera/inferência. Não usar fotos privadas em fixtures ou commits.

## 11. Ordem de implementação

1. **Spike (bloqueador):** auditar projeto e licenças; selecionar candidatos, exportar/carregar modelo, testar fotos de regiões diversas em aparelho Android; criar relatório com tamanho, latência e erros. Realizar também spike de vídeo (seção 7.1) para confirmar viabilidade da exportação protegida. Se modelo não estiver disponível, continuar editor manual com estado explícito de desenvolvimento, nunca simular detecções em produção.
2. **Fundação:** projeto Kotlin/Compose, tema, navegação, recursos de idioma, interfaces de imagem e detector, testes de coordenadas.
3. **Fluxo vertical P0:** CameraX + Photo Picker → detector → editor simples → tarja opaca → exportação e compartilhamento reais. Validar offline.
4. **Editor completo P0:** máscaras manuais, múltiplas máscaras, pixelização/desfoque, rotação, undo/redo, qualidade, erros e acessibilidade.
5. **Vídeo P0:** concluir gravação CameraX, detector/tracker temporal, revisão e ajuste manual por intervalo, renderização/exportação MP4 protegida, cancelamento e testes em aparelho físico.
6. **Robustez:** benchmark internacional, ajustes do modelo, limites de memória, privacidade, testes nos dez idiomas e aparelhos.
7. **P1 comercial:** lote e personalização, importação de vídeos e prévia ao vivo se validadas, AdMob/consentimento, Billing; implementar atrás de configurações/flags até teste concluído.
8. **Publicação:** revisar nome, licença e avisos, Data Safety, política de privacidade, conteúdo da loja, screenshots, App Bundle assinado, teste interno/fechado conforme exigência da conta e requisitos vigentes da Play Console.

## 12. Entregáveis do agente

- Código-fonte funcional, Gradle Wrapper e instruções de build/execução.
- Modelo e metadados com hash, versão, licença e processo reproduzível de conversão; se não aprovado, documentação explícita do bloqueio, sem binário incompatível.
- `README.md`, `docs/MODEL_CARD.md` (origem, entradas/saídas, métricas, limitações), `THIRD_PARTY_NOTICES.md` e relatório de testes por idioma/dispositivo/região.
- APK debug para testes quando ambiente permitir e AAB release na etapa de publicação (assinatura controlada pelo proprietário, não commitar chaves/segredos).
- Lista objetiva de pendências e comandos efetivamente executados; diferenciar testado, não testado e bloqueado.

## 13. Referências técnicas para consultar

- CameraX: https://developer.android.com/media/camera/camerax/architecture
- Captura: https://developer.android.com/media/camera/camerax/take-photo
- CameraX vídeo: https://developer.android.com/media/camera/camerax/video-capture
- Media3 Transformer: https://developer.android.com/media/media3/transformer
- Efeitos de vídeo: https://developer.android.com/media/media3/transformer/transformations
- CameraEffect: https://developer.android.com/reference/androidx/camera/core/CameraEffect
- OverlayEffect: https://developer.android.com/reference/androidx/camera/effects/OverlayEffect
- LiteRT Android: https://developers.google.com/edge/litert/android
- Detector customizado e requisitos de tensor/metadados: https://developers.google.com/edge/litert/libraries/task_library/object_detector
- Photo Picker: https://developer.android.com/training/data-storage/shared/photo-picker
- MediaStore: https://developer.android.com/training/data-storage/shared/media
- Pseudolocales: https://developer.android.com/guide/topics/resources/pseudolocales
- Idioma por aplicativo: https://developer.android.com/guide/topics/resources/app-languages
- Billing: https://developer.android.com/google/play/billing/integrate
- Ciclo de compra única: https://developer.android.com/google/play/billing/lifecycle/one-time
- AdMob / UMP: https://developers.google.com/admob/android/privacy
- Candidatos de pesquisa (licenças não validadas): https://huggingface.co/felipedutrain/placa-br-yolov11 e https://huggingface.co/qualcomm/License-Plates-Detector-Model

## 14. Comando inicial para o agente

> Leia este documento e o AGENTS.md do projeto. Inspecione o ambiente e produza uma lista curta das decisões técnicas, dependências, riscos de licença e tarefas da primeira fase. Em seguida, execute o spike de detecção local de fotos e o spike de gravação/exportação de vídeo protegido; comece a implementação do fluxo vertical P0. Priorize um protótipo executável em aparelho físico, sem backend, sem OCR e sem recursos comerciais prematuros. Não use pesos sem direitos de distribuição confirmados. Faça builds e testes disponíveis a cada etapa, registre limitações e apresente resultados verificáveis. Não finalize o MVP até validar exportação de fotos e vídeos, a correspondência das máscaras com a imagem orientada e a cobertura temporal das placas no MP4 final. Não confundir sobreposição na prévia com gravação protegida.

**Decisões ainda abertas:** nome/applicationId definitivos, modelo e datasets licenciados, desempenho real em dispositivos, identidade visual, preço e data de lançamento. Os valores de resolução, duração de vídeo, áudio padrão, divisão gratuito/Premium, thresholds, limites de lote e métricas são hipóteses de engenharia para validação, não resultados comprovados.
