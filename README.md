# AdCar (nome de trabalho)

Criador de anúncios de veículos para Android, 100% offline, com ocultação automática de placas. Plano vigente: [`PlateOff-MVP-v1.3.md`](PlateOff-MVP-v1.3.md) (v1.2 mantido como histórico). applicationId `br.app.king.adcar`; pacote do código `br.app.king.plateoff`.

## Build

```bash
# JDK com javac (o OpenJDK 17 instalado é só JRE; o JDK 25 padrão funciona com Gradle 9.6 / AGP 9.4.1)
./gradlew testDebugUnitTest assembleDebug
~/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` aponta para `~/Android/Sdk`. Release assinado lê `../chaves/keystore.properties` (fora do repositório).

## Estado — plano v1.3 (criador de anúncios)

| Passo v1.3 | Estado |
|---|---|
| 1. Modelo do anúncio + rascunhos locais (`core/listing`, JSON atômico em `files/listings/<id>/`) e tela Meus anúncios | Feito; 6 testes unitários; testado no emulador |
| 2. Fotos múltiplas: câmera em sequência (contador), importação múltipla, reordenar, capa, excluir, limite de 20 | Feito; testado no emulador (importação múltipla não testada) |
| 3. Revisão de placas: detecção em todas as fotos, grade com status, editor em modo anúncio com salvamento automático | Feito; teste instrumentado com detector falso; testado no emulador |
| 4. Dados do veículo: tipo (carro/moto/caminhão/van), marca, modelo, versão, ano validado, km/mi, preço com moeda e separador local, cidade, contato, destaques sugeridos por tipo e idioma + livres, observações; salvamento automático; cidade/contato pré-preenchidos do último anúncio | Feito; 7 testes unitários; testado no emulador em pt-BR e em 320 dp/fonte 200%/es |
| 4b. Cadastro em passos (UX): 6 telas curtas — tipo (cartões), marca/modelo/versão, ano/km, preço (único obrigatório), destaques, local/contato — com progresso tocável, “Por que isso importa” em cada passo, prévia ao vivo de como aparece no anúncio, “Pular” em passo opcional vazio, voltar do sistema volta um passo, foco e teclado por campo | Feito; 2 testes unitários (`DetailsStep`); testado no emulador em claro, escuro e 320 dp/fonte 200% |
| 4c. Local no Brasil: estado (27 UFs) → cidade com sugestões dos 5.571 municípios do IBGE, embutidos (offline, ≈90 KB), busca sem acento; nome livre aceito; local exibido “Cidade - UF” nas artes/texto. Fora do Brasil: cidade livre. CEP online fica para depois (decisão: sem rede por ora) | Feito; 5 testes unitários; testado no emulador |
| 2b. Captura guiada (kit AdCar-Guia-Fotos): roteiro de **6 fotos recomendadas** — dianteira ¾ esq. (capa), dianteira ¾ dir., traseira ¾ dir., traseira ¾ esq., painel, bancos traseiros (moto: motor; caminhão: bancos/cabine; van: área de carga) — e ângulos **opcionais** (frente, traseira, laterais, bancos dianteiros, porta-malas, motor, detalhes). Cartão com ilustração, instrução, progresso, Fotografar/Refazer e “Pular este ângulo”; roteiro troca a ilustração pela foto real com selo verde; câmera com dica e avanço automático; cada foto guarda o ângulo (`angle`), refazer substitui no lugar, recomendadas entram na posição do roteiro. Ilustrações do kit só para carro; demais tipos usam o diagrama vetorial | Feito; 6 testes unitários (roteiro, pendentes/progresso, substituição, posição); testado no emulador (claro/escuro) |
| 2c. Fotos: mínimo 4 e máximo 10 por anúncio (“Faltam N fotos”); destaques opcionais na foto — tocar num ponto e escrever a especificação (até 4 por foto, 60 caracteres), com sugestões tiradas dos dados já preenchidos (painel → km, motor → versão, demais → destaques); prévia com o mesmo desenho da exportação; na exportação, chave “Mostrar destaques nas fotos” | Feito; 8 testes unitários (limites, JSON, posição da etiqueta, sugestões); teste instrumentado (marcador só quando ligado; placa continua oculta); testado no emulador |
| 5. Templates: 6 modelos (Clássico, Etiqueta de preço, Colagem, Ficha técnica, Destaques, Minimalista) × 4 formatos (Feed 1:1, Feed 4:5, Stories 9:16, Marketplace 4:3), 6 cores com contraste garantido, prévia real e miniaturas; escolha salva no rascunho | Feito; 5 testes unitários; teste instrumentado de privacidade (placa mascarada nunca aparece em 48 renderizações; sem máscara é detectada em todas as 24); testado no emulador |
| 6. Texto do anúncio (`core/copy`): título + descrição gerados dos dados em pt/en/es (idioma independente do app, moeda e números no formato do idioma), editáveis, copiar título/descrição/tudo; enquanto não editado acompanha os dados, edições ficam no rascunho; regenerar com confirmação | Feito; 7 testes unitários; testado no emulador em pt-BR e em 320 dp/fonte 200%/es |
| 7. Exportação do pacote (`feature/export`): uma imagem por formato escolhido + fotos do anúncio com placas ocultas (opcional), JPEG sem EXIF com nomes neutros em ordem; salvar tudo na galeria (sem duplicar) ou compartilhar tudo de uma vez com o texto (também copiado) | Feito; 2 testes unitários; teste instrumentado do pacote (todos os formatos e fotos, sem placa, sem EXIF, nenhum original copiado); testado no emulador (galeria, seletor de compartilhamento, 320 dp/fonte 200%/es) |
| 7b. Capa do anúncio: **foto escolhida** (padrão; tocar na miniatura na exportação ou “Tornar capa” no menu da foto; a escolha fica em `coverPhotoId` e o roteiro guiado não a desloca) ou **arte do AdCar** opcional em 1600×1200 como 1ª imagem do pacote — com preço e dados (Mosaico) ou só fotos (composição 1 grande + 2) | Feito; 1 teste unitário (capa fixa, JSON); teste instrumentado (arte em 1º, 1600×1200, sem vazar placa, alternância foto/arte); testado no emulador |
| 9. Robustez e loja (parcial): release minificado validado com LiteRT; permissões injetadas pelo LiteRT/Play Asset Delivery/WorkManager removidas (só câmera fica); 10 fotos de 12 MP sem OOM; foto corrompida não derruba a exportação e é recusada na importação; estado sobrevive à morte do processo; AAB gerado; ficha, Segurança dos dados, política de privacidade e checklist em `docs/store/` | 2 testes instrumentados novos (`LargeListingTest`, `OfflineGuardTest`). Bloqueios para o Play: modelo treinado, chave de upload, política publicada (ver `docs/store/CHECKLIST.md`) |
| Ajuste automático de luz e cor (ligado por padrão, chave na exportação): níveis com teto de +0,5 EV, gama leve nas sombras, balanço de branco parcial (±8%), vibração +10%; pontual, aplicado antes das máscaras; detector usa a foto original. 12 MP em ~0,3 s no emulador | `AutoEnhanceTest` (6), `PhotoEnhancerTest` (antes/depois em fotos reais) |
| Detecção em blocos (foto inteira + 2×2 com 20% de sobreposição quando o lado ≥ 1,5× a entrada; junta por IoU e contenção, sem encolher a máscara) e conferência guiada: possível placa (candidata entre 50% e 100% do limiar, contorno âmbar e botão "Ocultar"), foto externa de frente/traseira sem placa, placa com confiança < 0,5; aviso na revisão com a contagem | `TilingReviewTest` (8), `TiledPlateDetectorTest` (placa de 30 px em 2048 só achada com blocos; sem duplicar; tempo real) |

Ferramenta rápida “Ocultar placas de uma foto” (fluxo anterior) continua disponível pela tela inicial.

## Identidade visual (AdCar Brand Kit v1.0 — conceito 05 “Movimento”)

- Recursos do kit copiados sem alteração para `app/src/main/res/` (prefixo `adcar_`): logo e símbolo vetoriais, launcher adaptativo (v26) + camada monocromática para ícone temático (v33), PNGs legados, cores. Os `ic_launcher*` antigos ficaram no projeto, sem uso. Kit original: `AdCar-Brand-Kit.zip`.
- Tema `ui/theme/Theme.kt` (`AdCarTheme`): tokens do kit para claro e escuro, sem cores dinâmicas; chips selecionados em cobalto (`adCarChipColors`); cantos 8/12/16/24 dp.
- Fonte Plus Jakarta Sans embutida (variável, OFL, `res/font/`), na interface e nas artes (`TemplateFonts`); sistema como fallback.
- Splash do Android 12+ (`values-v31/themes.xml`): fundo cobalto + símbolo branco. Janela: branco gelo / grafite.
- Home: assinatura vetorial, cartão “Criar anúncio” em destaque, atalho “Ocultar placas de uma foto”, Meus anúncios.
- Templates do kit: **Impacto** (fundo na cor de destaque, manchete, selo de preço menta, foto hero), **Mosaico** (até 3 fotos em cartões + área própria com modelo e preço) e **Editorial** (foto ampla, faixa branco gelo, dados separados por “|”) — primeiros da lista, Impacto é o padrão. Total: 9 templates.
- **Área segura de Stories** (`SafeArea`: 64/240/300 px em 1080×1920) aplicada a todos os templates; teste instrumentado compara render com/sem texto e exige o texto dentro dela.
- Atalhos da home com fluxo real (`ListingGoal`): **Story** (anúncio já com só 9:16 e Impacto) e **Fotos para marketplace** (fotos → placas → exportação só das fotos limpas, sem arte nem texto; botão para virar anúncio completo com as mesmas fotos). Vídeo fica sem atalho até a v1.1.
- Paleta das artes: cobalto, grafite e menta da marca + vermelho, verde e laranja (o amarelo saiu; anúncios antigos mantêm a cor salva).

## Estado da base (fase 1 — fundação + fluxo vertical sem modelo)

| Item | Estado |
|---|---|
| Câmera (CameraX), flash, permissão negada → galeria/configurações | Implementado, **não testado em aparelho** |
| Photo Picker com cópia para cache privado | Implementado, não testado em aparelho |
| Decodificação amostrada + EXIF (inclusive espelhado) | Implementado; transformação EXIF com teste unitário |
| Editor: adicionar, selecionar, mover, redimensionar, rotacionar, excluir, desfazer/refazer, comparar original | Implementado, não testado em aparelho |
| Estilos tarja / pixelização / desfoque com intensidade mínima proporcional à placa | Implementado, não testado em aparelho |
| Estado do editor sobrevive à morte de processo (SavedStateHandle) | Implementado, não testado |
| Exportação JPEG sem EXIF, nome neutro, MediaStore (API 29+) e legado (26–28), compartilhamento via FileProvider | Implementado, não testado em aparelho |
| Limpeza de temporários (> 24 h) na abertura | Implementado |
| Strings en / pt-BR / es, seletor de idioma por app (locale config gerado) | Implementado |
| Detector LiteRT (`LiteRtPlateDetector`): letterbox bilinear igual ao OpenCV, NMS, thresholds do `.json` do modelo | Implementado; **teste golden no emulador aprovado** (6 imagens, IoU ≥ 0,92 contra o Python) |
| Modelo de produção em `assets/models/plate_detector.tflite` | **Pendente**: treino no Colab (`ml/`). Sem o arquivo, o app usa `UnavailablePlateDetector` e avisa o usuário |
| Decodificação em sRGB (perfis ICC convertidos, igual ao treino) | Implementado e verificado no emulador |
| Pan/zoom no editor (pinça, arrastar com zoom, duplo toque alterna encaixe ↔ 2,5×), máscaras alinhadas em qualquer zoom | Implementado; testado no emulador (duplo toque, pan, mover máscara com zoom); pinça só por teste unitário (adb não faz multitoque) |
| Confirmação ao sair sem salvar + exclusão do gesto "voltar" do sistema na faixa da máscara | Implementado e testado no emulador (bug encontrado no teste: arrastar perto da borda fechava o editor e apagava a foto) |
| Configurações (DataStore): estilo padrão, tamanho de exportação (Compacto/Padrão/Original limitado pela memória), unidade de distância (km/mi, padrão pelo país), idioma por app (Android 13+), privacidade, sobre/licenças | Implementado; testado no emulador |
| Compartilhar (FileProvider, só a cópia processada) | Testado no emulador |
| Toque para focar (anel visual) e pinça para zoom na câmera; ícones com fundo para contraste | Implementado; foco testado no emulador, pinça não (adb sem multitoque) |
| Layout em 320 dp + fonte 200% (critério do plano): aviso recolhível sobre a foto, ferramentas com rolagem (≤ 25% da altura), estilos em chips, Salvar/Compartilhar quebram linha sem truncar | Testado no emulador em es, pt-BR e en |
| Traduções empacotadas (`values-pt`, `values-es`) | Corrigido: pt-BR não entrava no APK. `LocaleResourcesTest` instrumentado cobre |
| Testes instrumentados | Pendente |

Testes executados (25/11/2026):
- Unitários: 54/54 (inclui repositório de anúncios, formatação de preço, regras de entrada, formulário do veículo, contas de layout e contraste dos templates) (geometria, letterbox, EXIF, codec, pós-processamento/NMS, bilinear vs. valores do OpenCV, config do modelo, viewport de zoom/pan, política de tamanho de exportação).
- Instrumentado no emulador API 36 (AVD `PlateOff_API_36`): 5/5 — `TemplateRenderTest` (2 testes de privacidade dos templates), `GoldenDetectorTest` (detector Kotlin reproduz as caixas do Python com o mesmo `.tflite`), `LocaleResourcesTest` (pt-BR, pt-PT, es, en e fallback no APK instalado) e `ReviewViewModelTest` (detecção grava máscaras/status e não sobrescreve foto conferida).
- Manual no emulador: câmera abre, captura → editor com aviso de detecção indisponível, adicionar máscara, salvar em `Pictures/PlateOff` (JPEG sem EXIF, perfil sRGB genérico). Depois: zoom/pan, configurações, confirmação de descarte e compartilhar também testados no emulador. Aparelho físico: não testado.

Para adicionar o modelo treinado: copiar `plate_detector.tflite` e `plate_detector.json` (de `ml/scripts/export_tflite.py`) para `app/src/main/assets/models/`.

## Estrutura

```
core/geometry   máscaras (centro/tamanho normalizados, rotação em pixels), letterbox, EXIF, codec
core/image      ImageLoader (amostragem + EXIF), MaskRenderer (prévia = exportação), JpegWriter
core/detection  PlateDetector, LiteRtPlateDetector, LetterboxResampler, DetectionPostprocess, PlateDetectors
core/storage    TempStore (cache privado), Exporter (galeria, compartilhamento)
feature/camera  CameraScreen
feature/editor  EditorViewModel, EditorScreen, Viewport (zoom/pan)
feature/settings SettingsScreen
core/settings   SettingsStore (DataStore), ExportSizePolicy
```
