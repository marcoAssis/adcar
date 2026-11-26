# Lançamento — teste fechado no Brasil

## Bloqueios (antes do 1º envio ao Play)

1. **Modelo do detector não está no app.** Sem `assets/models/plate_detector.tflite` a detecção automática fica
   indisponível (só máscara manual). Treinar no Colab (`ml/colab/PlateOff_train.ipynb`), avaliar (incluindo motos
   e caminhões), conferir licenças e só então empacotar. A ficha só pode prometer ocultação automática depois disso.
2. ~~**`applicationId` definitivo.**~~ Decidido: `br.app.king.adcar` (nome adCar). O pacote do código segue
   `br.app.king.plateoff` (interno, não aparece na loja). Conferir disponibilidade ao criar o app no Play Console.
3. **Chave de upload.** O build lê `../chaves/keystore.properties` (fora do repositório); não existe nesta máquina.
   Gerar a chave de upload e ativar o Play App Signing.
4. **Política de privacidade publicada** (`PRIVACY_POLICY.md`, revisar e hospedar) e e-mail de contato.

## Verificado nesta fase (passo 9)

| Item | Resultado |
|---|---|
| Release minificado (R8 + shrink) | Compila; LiteRT funciona minificado (detecção rodou com modelo de teste no APK release) |
| Permissões finais | Só câmera (+ armazenamento no Android 8–9). Removidas as injetadas pelo LiteRT/Play Asset Delivery/WorkManager: rede, serviço em 1º plano, wake lock, boot e um receptor exportado |
| Offline | Sem permissão de internet; `OfflineGuardTest` protege contra regressão |
| 10 fotos de 12 MP | Pacote completo (3 formatos + capa + fotos) sem OOM; memória nativa +97 MB no pico; 0,4 s para artes e 2 s no total (emulador x86_64 — medir no aparelho de referência) |
| Foto corrompida | Não derruba a exportação (fica de fora com aviso); importação recusa arquivo que não é imagem |
| Morte do processo | Volta no mesmo passo com os dados (aberto pelo ícone ou recentes) |

## Teste fechado

- Conta pessoal nova no Play: exige teste fechado com testadores ativos por um período mínimo antes da produção
  (hoje 12 testadores por 14 dias — **confirmar no Play Console**, a regra muda).
- Gerar **AAB** (`./gradlew bundleRelease`) — o Play entrega só a ABI do aparelho (o APK universal tem 22 MB por
  causa das 4 ABIs do LiteRT).
- Classificação indicativa (questionário IARC), público-alvo (18+ sugerido: compra/venda de veículos), sem anúncios.
- Roteiro para testadores: criar anúncio com 6+ fotos reais, conferir placas, gerar Story e pacote, compartilhar
  no WhatsApp/marketplace, e reportar placa não ocultada (com print sem expor a placa).
- Aparelho de referência a definir (plano: medir “3 imagens ≤ 3 s”).
