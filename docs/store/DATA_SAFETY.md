# Segurança dos dados (Play Console) — respostas propostas

Base técnica (verificada no APK de release, 26/11/2026): permissões = `CAMERA` e `WRITE_EXTERNAL_STORAGE` (só
Android 8–9). **Sem `INTERNET`**: o app não consegue enviar dados pela rede. Teste instrumentado
`OfflineGuardTest` falha se alguma dependência voltar a injetar rede ou serviço em segundo plano.

| Pergunta | Resposta |
|---|---|
| O app coleta ou compartilha algum dos tipos de dados exigidos? | **Não** |
| Dados criptografados em trânsito? | Não se aplica (não há transmissão) |
| O usuário pode pedir exclusão dos dados? | Dados ficam só no aparelho; excluir um anúncio apaga fotos, máscaras e dados; desinstalar apaga tudo |
| Fotos e vídeos | Processados **apenas no aparelho** (não contam como “coletados” pelo Play, pois não saem do aparelho) |
| Compartilhamento iniciado pelo usuário | Imagens/texto enviados pelo seletor do Android a apps escolhidos pelo usuário — fora do controle do app |
| Backup | Desativado (`allowBackup=false` + regras de extração vazias) |

Observação: se no futuro entrar busca por CEP/FIPE online, crash reporting ou analytics, estas respostas mudam.
