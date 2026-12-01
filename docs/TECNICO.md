# Quick Revive: documentação técnica

## Arquitetura

```
app/src/main/java/com/quickrevive/app/
├── QuickReviveApp.kt, AppContainer.kt, MainActivity.kt   DI manual (mesmo padrão da Rainha Carmesim)
├── capture/
│   ├── WhatsAppListenerService.kt   NotificationListenerService: lê só com.whatsapp
│   ├── NotificationTextParser.kt    notificação "crua" → mensagens (código puro, testado)
│   └── CaptureSetup.kt              checagem das liberações e atalhos para as telas do sistema
├── domain/
│   ├── DeletionDetector.kt          reconhece "Esta mensagem foi apagada" e escolhe a original
│   ├── MessageKey.kt                chave de deduplicação
│   ├── MediaPlaceholder.kt          "📷 Foto", "🎤 Mensagem de voz"… → tipo MEDIA
│   ├── RetentionPolicy.kt, Formatters.kt
├── data/db, data/repo               Room (tabela messages) e DataStore (preferências)
├── notify/DeletedAlertNotifier.kt   aviso "Fulano apagou uma mensagem"
├── feature/                         telas: onboarding, deleted, chats, chat, settings
├── ui/                              tema, componentes e navegação
└── update/                          atualizador via GitHub Releases (copiado da Rainha)
```

## Fluxo da captura

1. O WhatsApp publica ou atualiza uma notificação, e o Android chama `onNotificationPosted`.
2. O serviço descarta tudo que não é `com.whatsapp`. Em seguida converte a notificação para `RawNotification`:
   - usa `NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification` para obter a lista de mensagens, com remetente e horário de cada uma;
   - quando a notificação não tem esse estilo, usa `EXTRA_TITLE` e `EXTRA_TEXT`.
3. O `NotificationTextParser` descarta o que não é mensagem: o resumo do grupo de notificações (`FLAG_GROUP_SUMMARY`), chamadas (`category = call`), "N mensagens de M conversas", "Verificando novas mensagens" e as respostas do próprio usuário (mensagem sem `person`). Ele também tira o contador "(3 mensagens)" do título da conversa.
4. Cada mensagem segue um de dois caminhos:
   - **Mensagem normal:** é gravada com `INSERT OR IGNORE` pela `MessageKey`, um hash de conversa + remetente + horário + texto. O WhatsApp reenvia todas as mensagens anteriores da conversa a cada mensagem nova, e é essa chave que evita duplicar.
   - **"Esta mensagem foi apagada"** (pt/en/es, com ou sem ícone ou itálico): o `DeletionDetector` procura entre as mensagens ainda não apagadas daquele remetente naquela conversa.
     - Primeiro procura uma com o mesmo horário, com tolerância de 2 s. O WhatsApp mantém o horário original da mensagem.
     - Se não achar, pega a mais recente até o horário da exclusão, dentro de 3 dias.
     - Se não houver nenhuma, grava um registro `UNKNOWN`: alguém apagou algo que o app não chegou a ver.
5. A marcação guarda uma `deletion_key` única. O aviso de apagada continua aparecendo nas próximas atualizações da notificação, e essa chave impede que ele seja processado de novo (o que marcaria outra mensagem).
6. Todo o processamento passa por um `Mutex` no `MessageRepository`, porque as notificações chegam em rajadas.

## Por que o app perde mensagens às vezes

- **Conversa aberta ou silenciada:** o WhatsApp não gera notificação, então não há o que ler.
- **Serviço morto pelo sistema:** alguns fabricantes encerram serviços em segundo plano. Por isso o passo a passo pede a exclusão da otimização de bateria. O serviço também chama `requestRebind` quando é desconectado e, ao reconectar, relê as notificações que ainda estão na barra.
- **Apagada antes da notificação:** acontece, por exemplo, quando o celular estava sem internet e a mensagem e a exclusão chegaram juntas. Nesse caso o app só registra que algo foi apagado.
- **Mudanças no WhatsApp:** se o WhatsApp mudar o texto do aviso de apagada ou o formato da notificação, ajuste `DeletionDetector.deletionTexts` e o `NotificationTextParser`. Os dois são cobertos por testes.

## Banco

Uma tabela, `messages`:

| coluna | uso |
|---|---|
| `msg_key` | chave única de deduplicação |
| `chat`, `sender`, `is_group` | conversa e remetente, pelos nomes que aparecem na notificação |
| `text`, `kind` | texto original e tipo (`TEXT`, `MEDIA`, `UNKNOWN`) |
| `posted_at` | horário da mensagem segundo o WhatsApp |
| `captured_at` | quando o app guardou a mensagem (base da retenção) |
| `deleted`, `deleted_at`, `deletion_key` | marcação de apagada |

A retenção remove só as mensagens **não** apagadas com `captured_at` mais antigo que o corte. Ela roda quando o serviço conecta, quando o app abre e quando o usuário muda a opção.

Mudanças no esquema exigem subir a `version` do `AppDatabase` e escrever uma `Migration`; o esquema é exportado em `app/schemas/`.

## Permissões

| Permissão | Para quê |
|---|---|
| Acesso às notificações (`BIND_NOTIFICATION_LISTENER_SERVICE`) | ler as notificações do WhatsApp; liberada pelo usuário nas configurações |
| `POST_NOTIFICATIONS` | aviso de mensagem apagada (opcional) |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | pedir a exclusão da otimização de bateria |
| `INTERNET`, `REQUEST_INSTALL_PACKAGES` | atualizador |

`allowBackup=false` e `data_extraction_rules.xml` mantêm as mensagens fora do backup na nuvem e da transferência entre aparelhos.
