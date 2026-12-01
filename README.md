<p align="center">
  <img src="docs/icon.png" width="160" alt="Ícone do Quick Revive">
</p>

<h1 align="center">Quick Revive</h1>

<p align="center">
  <b>Leia as mensagens que apagaram no seu WhatsApp.</b><br>
  App Android nativo, sem anúncios, sem conta e sem servidor: tudo fica no aparelho.
</p>

<p align="center">
  <a href="https://github.com/MatheusTogni/QuickRevive/releases/latest"><img src="https://img.shields.io/github/v/release/MatheusTogni/QuickRevive?label=baixar%20APK&color=38BDF8&style=for-the-badge" alt="Baixar a versão mais recente"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-0E4D73?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0E4D73?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin + Jetpack Compose">
</p>

---

## O que ele faz

**🗑️ Apagadas.** Quando alguém apaga uma mensagem que já tinha chegado como notificação, ela aparece aqui com o texto original, quem mandou, a conversa e os horários de envio e de exclusão.

**💬 Conversas.** Tudo o que chegou por notificação fica guardado por conversa, com busca por nome ou texto. Nas conversas as apagadas aparecem em destaque, e um filtro mostra só elas.

**🔔 Aviso na hora.** Uma notificação avisa "Fulano apagou uma mensagem" e mostra o texto. Dá para desligar.

**🙈 Conversas ignoradas.** Escolha conversas que o app não deve guardar.

**🧹 Retenção.** As mensagens comuns ficam guardadas por 7, 30 ou 90 dias, ou para sempre. As apagadas ficam até você limpar.

**⬆️ Atualização pelo próprio app.** Ele verifica se há versão nova no GitHub, baixa, confere a integridade (SHA‑256) e abre o instalador do Android.

## Instalar

1. Baixe o `QuickRevive.apk` na [última release](https://github.com/MatheusTogni/QuickRevive/releases/latest).
2. Abra o arquivo no celular e autorize a instalação de apps desta fonte, se o Android pedir.
3. Abra o app e siga o passo a passo para **liberar o acesso às notificações**.
   - **Android 13 ou mais novo:** se a opção aparecer cinza ou com o aviso "configuração restrita", abra **Configurações › Apps › Quick Revive**, toque nos três pontinhos (⋮) e em **Permitir configurações restritas**. Depois tente de novo. Essa trava existe para todo app instalado fora da Play Store.
4. Recomendado: libere o app da **otimização de bateria**. Sem isso, alguns celulares (Xiaomi, Samsung, Motorola…) fecham o serviço e o app perde mensagens.

## Como funciona e limitações

Sem root, nenhum app consegue ler o banco do WhatsApp. O Quick Revive lê **as notificações** que o WhatsApp mostra, que é o que todos os apps desse tipo fazem. Por isso ele tem limites:

- Só é guardado o que **chegou como notificação**. Não são capturadas mensagens de uma conversa aberta na tela nem de conversas silenciadas, e nada é capturado com as notificações do WhatsApp desligadas.
- Se a pessoa apagar **antes** de a notificação chegar, o app mostra que algo foi apagado, mas não o conteúdo.
- **Fotos, áudios e vídeos não são guardados**, só o rótulo ("📷 Foto", "🎤 Mensagem de voz").
- Mensagens editadas aparecem como uma mensagem nova.
- Só o WhatsApp comum (`com.whatsapp`); o WhatsApp Business não é monitorado.

Os detalhes estão em [docs/TECNICO.md](docs/TECNICO.md).

## Privacidade

O app não tem conta, anúncios nem servidor. As mensagens ficam num banco local, ficam **fora do backup do Google** e não vão para outro aparelho na transferência. A única conexão com a internet é a verificação de atualizações no GitHub. Apenas as notificações do WhatsApp são lidas; as dos outros apps são ignoradas na mesma hora.

## Para desenvolvedores

```bash
./gradlew testDebugUnitTest   # testes
./gradlew assembleRelease     # APK em app/build/outputs/apk/release/
```

Requer JDK 17 e Android SDK 35, ou o Android Studio. Sem a chave oficial configurada, o build local é assinado com a chave de debug.

- [docs/TECNICO.md](docs/TECNICO.md): arquitetura e funcionamento da captura
- [docs/RELEASING.md](docs/RELEASING.md): como publicar uma nova versão

## Licença

[MIT](LICENSE)
