# AdCar — Plano do MVP Android v1.3

**Produto:** King Apps · **Distribuição:** Google Play; validação no Brasil, expansão global
**Versão do plano:** 1.3 — reposicionamento: criador de anúncios de veículos, com ocultação automática de placa como diferencial
**Substitui:** `PlateOff-MVP-v1.2.md` (mantido como histórico; decisões técnicas dele continuam valendo onde não forem alteradas aqui)

### O que mudou da v1.2 para a v1.3

| Tema | v1.2 | v1.3 |
|---|---|---|
| Produto | Câmera que oculta placas | **Criador de anúncios de veículos**: fotos → placas ocultadas → template → imagens e texto prontos para publicar |
| Veículos | Carros | **Carros, motos, caminhões, vans e utilitários** |
| Várias fotos | P1 (lote) | **P0**: um anúncio tem várias fotos |
| Saída | 1 JPEG por foto | **Pacote do anúncio**: imagens em formatos de rede social/marketplace + texto do anúncio |
| Persistência | Nenhuma | **Rascunhos de anúncio locais** (editar e reexportar) |
| Nome | PlateOff | **AdCar** (nome de trabalho; loja: “AdCar: Criador de Anúncios”). Pendências: domínios adcar.app/.com/.com.br registrados por terceiros; app parecido “Car Ad - Tabela FIPE” na App Store BR; busca INPI/USPTO/EUIPO obrigatória; “Car” no nome vs. escopo de veículos (compensar no subtítulo) |
| Monetização | Compra única pós-validação | Compra única pós-validação; Premium natural: templates extras, logo/cores da revenda, lote grande |

## 1. Missão

Ajudar quem vende um veículo — particular, lojista, revendedor de motos, frotista — a montar **em minutos, no celular e offline**, um anúncio com aparência profissional: fotos com as placas já ocultadas, layout com preço e dados principais, e texto pronto para colar em qualquer marketplace ou rede social.

Fluxo: **fotografe ou importe → placas ocultadas automaticamente → escolha o template → preencha os dados → exporte imagens e texto.**

Não integrar marketplaces nem publicar automaticamente; usar o compartilhamento nativo do Android. O núcleo funciona em modo avião, sem cadastro, backend, OCR ou upload.

## 2. Regras para o agente

Valem as da v1.2, mais:
- Templates renderizados **no aparelho** (Compose/Canvas → bitmap), sem servidor nem download obrigatório.
- Texto do anúncio gerado **por template local e traduzido** (sem LLM remoto). Revisável e editável pelo usuário.
- Nenhum dado do anúncio (preço, telefone, fotos) sai do aparelho, exceto quando o próprio usuário compartilha.
- Nada de logos de montadoras, marketplaces ou fontes/arte de terceiros sem licença nos templates.

## 3. Escopo funcional

| Recurso | Prioridade | Regra |
|---|---|---|
| Câmera e importação de **várias** fotos | P0 | Câmera traseira + Photo Picker múltiplo; **mínimo 4 e máximo 10 fotos** por anúncio; captura guiada com 6 fotos recomendadas (4 diagonais + painel + bancos traseiros) e ângulos opcionais, ilustrações do kit AdCar-Guia-Fotos; destaques opcionais marcados na foto (ponto + texto, até 4 por foto, sugestões vindas dos dados do veículo) |
| Ocultação automática de placas | P0 | Detector local em todas as fotos; editor manual por foto (já implementado: mover, redimensionar, girar, pan/zoom, desfazer) |
| Revisão de placas | P0 | Grade de fotos com status (placas detectadas / nenhuma / falha); abrir qualquer foto no editor; aviso “Confira se todas as placas estão ocultas” |
| Dados do veículo | P0 | Tipo (carro, moto, caminhão, van/utilitário), marca e modelo (texto livre), versão, ano, km, preço (moeda local), cidade, contato (telefone/WhatsApp opcional), opcionais/destaques em lista, observações |
| Templates | P0 | Pacote inicial de 6 a 8 layouts: capa com foto principal + preço + dados; colagem 2–4 fotos; ficha técnica; “destaques”. Cores ajustáveis |
| Formatos de saída | P0 | Feed 1:1 e 4:5, stories/status 9:16, capa de marketplace 4:3; exporta só os escolhidos |
| Texto do anúncio | P0 | Gerado a partir dos dados (título + descrição + destaques + contato), por idioma; editável; botão copiar |
| Exportar/compartilhar | P0 | Imagens achatadas, sem EXIF, nunca a foto original; salvar na galeria ou compartilhar várias imagens de uma vez; capa = foto escolhida pelo usuário (padrão) ou arte do AdCar opcional (com ou sem preço/dados) |
| Rascunhos | P0 | Anúncios salvos localmente (dados + máscaras + fotos no armazenamento privado); lista de anúncios; excluir apaga tudo |
| Configurações | P0 | Idioma, estilo padrão de máscara, tamanho de exportação, moeda/unidade (km/mi), contato padrão, privacidade |
| Logo e cores da revenda | P1 (Premium) | Logo local sobre fundo opaco; cores do lojista aplicadas aos templates |
| Templates extras | P1 (Premium) | Pacotes adicionais |
| Marca d’água “feito com o app” | Decisão aberta | Se houver no grátis: pequena e removível no Premium |
| Vídeo | v1.1+ | Spike de viabilidade mantido (seção 8 da v1.2) |

Fora de escopo: publicação automática em marketplaces, consulta de placa/FIPE online, OCR, remoção de fundo, cadastro, CRM, iOS.

## 4. Telas

1. **Início — Meus anúncios:** lista de rascunhos (capa, título, preço, data) e botão “Novo anúncio”. Abre direto na câmera se não houver anúncios.
2. **Fotos:** câmera com contador e miniaturas, ou importação múltipla. Reordenar (a primeira é a capa), excluir.
3. **Revisão de placas:** grade com status por foto; tocar abre o editor de máscaras (já existente).
4. **Dados do veículo:** formulário curto em uma tela, com o tipo de veículo no topo; só tipo e preço são obrigatórios.
5. **Template:** carrossel de templates com prévia real (fotos e dados do usuário); seletor de cores; seletor de formatos.
6. **Exportar:** prévia das imagens geradas + texto do anúncio (editável, copiar); salvar na galeria / compartilhar todas.
7. **Configurações** (já existente, ampliada).

Ações principais com uma mão; layout validado em 320 dp com fonte em 200% (já atendido no editor).

## 5. Arquitetura (incremental sobre o código atual)

Mantém: Kotlin, Compose, Material 3, CameraX, LiteRT, DataStore, módulo único, sem DI framework.

Novos pacotes:

```text
core/listing/     modelo do anúncio (Listing, VehicleInfo, VehicleType), repositório local
core/template/    definição dos templates (dados declarativos), renderizador Canvas, formatos
core/copy/        gerador de texto do anúncio por idioma (frases traduzidas em strings.xml, só linhas preenchidas)
feature/listings/ lista de anúncios
feature/photos/   captura/importação múltipla e reordenação
feature/review/   grade de revisão de placas (reusa feature/editor)
feature/details/  formulário de dados do veículo
feature/compose/  escolha de template, cores e formatos, exportação
```

- **Persistência:** cada anúncio numa pasta privada `files/listings/<id>/` com `listing.json` (dados + máscaras por foto) e as fotos importadas. JSON simples com `org.json` ou kotlinx-serialization; Room só se a lista crescer a ponto de exigir consultas.
- **Templates (decisão revista na implementação):** cada template é uma função curta de desenho sobre um kit comum (`core/template/Draw.kt`: foto “cover”, texto que encolhe até caber com “…”, selos, degradês), com medidas relativas ao formato — mais simples que uma linguagem declarativa para 6 templates × 4 formatos. Prévia e exportação usam o mesmo código. Fotos só entram pelos `TemplatePhotos` (máscaras já aplicadas). Cor de destaque como texto passa por `readableOn` (contraste ≥ 4,5:1).
- **Fotos no template** já vêm mascaradas (MaskRenderer) e recortadas por “cover” com foco ajustável.
- **Texto do anúncio (implementado):** título e descrição separados (marketplaces pedem os dois; “Copiar tudo” junta para redes sociais). Idioma do texto escolhido na tela (pt/en/es), independente do idioma do app; recursos carregados com `createConfigurationContext`. Rascunho guarda só o que o usuário editou (`adTitle`/`adBody`; `null` = automático, acompanha os dados). Destaques e observações não são traduzidos. Moeda sem símbolo no idioma usa o símbolo do país dela (BRL em es → “R$”).
- **Exportação (implementado):** pacote gerado ao abrir a tela em `cache/exports/pkg-<id>/` (recriado a cada vez; limpeza em 24 h): templates no tamanho exato do formato, depois as fotos mascaradas no tamanho de exportação das Configurações, uma por vez. Ordem e nomes `AdCar_<data>_<nn>_<tipo>.jpg`. Compartilhar usa `ACTION_SEND_MULTIPLE` + `EXTRA_TEXT` e copia o texto (muitos apps ignoram o texto). Templates usam o idioma do app; o texto, o idioma escolhido.
- **Brand Kit AdCar (implementado):** identidade “Movimento”, tema, Plus Jakarta Sans, templates Impacto/Mosaico/Editorial, área segura de Stories e atalhos Story / Fotos para marketplace (`ListingGoal`). Divergências do kit ainda abertas: vídeo (v1.1), 10 idiomas (plano: 3), título da loja (“Crie Anúncios de Carros” × “Criador de Anúncios”).
- **Fontes:** fontes de licença aberta embutidas (ex.: Inter / Noto Sans para cobrir hi, vi e outros scripts), com fallback do sistema.

## 6. Detector

Sem mudança de abordagem (seção 6 da v1.2 e `ml/README.md`): YOLOX-nano, Open Images, LiteRT, paridade app × Python já validada.

**Ajuste de escopo:** o conjunto de validação precisa incluir **motos** (placa menor, posição variável), **caminhões** (placas sujas, faixas refletivas) e **vans**. Meta de recall por tipo de veículo além de por região. O Open Images inclui motos e caminhões com placa, mas a cobertura brasileira de motos precisa de fotos próprias.

## 7. Privacidade

Valem as regras da v1.2 (seção 7), mais:
- Rascunhos ficam só no armazenamento privado; sem backup na nuvem (regras de extração já configuradas).
- Telefone e preço só entram nas imagens/texto exportados se o usuário preencher.
- Excluir um anúncio apaga fotos, máscaras e dados.

## 8. Internacionalização

Mesma base da v1.2: en (fallback), pt (`values-pt`), es; demais idiomas após validação.

Novos cuidados:
- Termos por país: placa / matrícula / patente; carro / auto / coche; moto / motocicleta.
- Moeda e número no formato local (`NumberFormat`), km ou milhas por configuração.
- Texto do anúncio com gramática por idioma (plurals, ordem de adjetivos); revisão por falante nativo antes da loja.

## 9. Monetização (pós-validação)

Grátis: anúncios ilimitados, ocultação de placas, templates básicos, texto do anúncio. Premium (compra única): templates extras, logo e cores da revenda, mais fotos por anúncio, sem marca d’água (se houver). Sem anúncios dentro do fluxo de criação.

## 10. Critérios de aceite do MVP

| Área | Aceite |
|---|---|
| Fluxo completo offline | Criar anúncio com 10 fotos (mínimo 4), ocultar placas, preencher dados, gerar 3 formatos e texto, compartilhar — em modo avião |
| Placas | Todas as fotos passam pela detecção; revisão por foto; nenhuma exportação com foto original |
| Templates | 6+ templates × 4 formatos sem texto cortado (320 dp e fonte 200% nas telas; títulos longos nos templates com redução/quebra controlada) |
| Rascunhos | Fechar e reabrir o app preserva o anúncio; excluir apaga tudo |
| Texto | Gerado nos 3 idiomas, com moeda/número locais, editável |
| Desempenho | Gerar 3 imagens de um anúncio em ≤ 3 s no aparelho de referência |
| Memória | 10 fotos de 12 MP sem OOM (miniaturas + render sob demanda) |
| Privacidade | Nenhum tráfego de rede no fluxo |

## 11. O que já está pronto (reaproveitado)

- Câmera (foto, flash, foco por toque, zoom), Photo Picker, decodificação em sRGB com EXIF.
- Editor de máscaras completo (tarja, pixelização, desfoque, rotação, pan/zoom, desfazer, confirmação de descarte).
- Detector LiteRT com paridade validada; pipeline de treino em `ml/`.
- Exportação JPEG sem metadados, compartilhamento via FileProvider, política de tamanho.
- Configurações (DataStore), i18n en/pt/es, layout acessível no editor.
- 34 testes unitários + 2 instrumentados.

## 12. Ordem de implementação

1. **Modelo do anúncio + persistência** (`core/listing`) e tela **Meus anúncios**.
2. **Fotos múltiplas:** captura em sequência, importação múltipla, reordenação, capa.
3. **Revisão de placas** em grade, reusando detector e editor por foto.
4. **Dados do veículo** (formulário + tipo de veículo + moeda/km locais).
5. **Motor de templates** (definição declarativa + renderizador + formatos) com 2 templates; depois completar 6–8.
6. **Texto do anúncio** por idioma.
7. **Exportação do pacote** (várias imagens + texto, compartilhar múltiplo).
8. Treino do modelo (Colab) e integração; validação incluindo motos/caminhões.
9. Robustez, teste fechado no Brasil, loja.
10. Pós-validação: Premium (logo/cores/templates), vídeo, demais idiomas.

## 13. Decisões abertas

Busca por CEP (exige rede; adiada) e listas de regiões/cidades de outros países (ex.: GeoNames, CC BY); confirmação do nome AdCar após busca de marca; applicationId definitivo (hoje `br.app.king.plateoff`); marca d’água no grátis; conjunto de templates iniciais (estilos visuais); campos obrigatórios por tipo de veículo; aparelho de referência; preço do Premium.
