package com.quickrevive.app.capture

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.quickrevive.app.QuickReviveApp
import com.quickrevive.app.data.repo.DeletionResult
import com.quickrevive.app.domain.DeletionDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Lê as notificações do WhatsApp e guarda as mensagens. Só olha o pacote `com.whatsapp`;
 * as notificações de outros apps são ignoradas na primeira linha de [onNotificationPosted].
 */
class WhatsAppListenerService : NotificationListenerService() {

    companion object {
        const val WHATSAPP = "com.whatsapp"
        private const val TAG = "QuickRevive"

        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val container get() = (application as QuickReviveApp).container

    /** Últimas mensagens vistas em cada notificação (pela `key`), para notar quando uma some. */
    private val lastSeen = ConcurrentHashMap<String, List<ParsedMessage>>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        container.listenerConnected.value = true
        scope.launch { container.maintenance() }
        // Guarda o que já está na barra de notificações quando o serviço (re)conecta.
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        container.listenerConnected.value = false
        // Pede ao sistema para religar o serviço (ex.: depois de o app ser atualizado).
        runCatching { NotificationListenerService.requestRebind(ComponentName(this, WhatsAppListenerService::class.java)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn)
    }

    /**
     * O WhatsApp não avisa quando alguém apaga uma mensagem: ele só remove a notificação. Como ele
     * também remove ao ler a conversa, as mensagens ficam só pendentes; quem confirma é o
     * [WhatsAppScreenService], olhando a conversa aberta.
     */
    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        if (sbn.packageName != WHATSAPP) return
        val previous = lastSeen.remove(sbn.key)
        val messages = parse(sbn) ?: previous ?: return
        markPending(messages)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun parse(sbn: StatusBarNotification): List<ParsedMessage>? {
        val raw = try {
            toRaw(sbn.notification)
        } catch (e: Exception) {
            Log.w(TAG, "Notificação do WhatsApp em formato inesperado", e)
            return null
        }
        return NotificationTextParser.parse(raw).takeIf { it.isNotEmpty() }
    }

    private fun markPending(messages: List<ParsedMessage>) {
        val real = messages.filterNot { DeletionDetector.isDeletionText(it.text) }
        if (real.isEmpty()) return
        scope.launch {
            runCatching { container.messages.markPending(real) }
                .onFailure { Log.w(TAG, "Falha ao marcar pendentes", it) }
        }
    }

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName != WHATSAPP) return
        val parsed = parse(sbn) ?: return

        // Mensagem que estava na notificação e sumiu dela numa atualização: pode ter sido apagada.
        val previous = lastSeen.put(sbn.key, parsed)
        if (previous != null) markPending(previous - parsed.toSet())

        scope.launch {
            val ignored = container.settings.ignoredChats.first()
            val alerts = container.settings.deletedAlerts.first()
            for (m in parsed) {
                if (m.chat in ignored) continue
                try {
                    if (DeletionDetector.isDeletionText(m.text)) {
                        val result = container.messages.handleDeletion(m)
                        if (alerts) {
                            when (result) {
                                is DeletionResult.Recovered -> container.notifier.notifyDeleted(result.message)
                                is DeletionResult.Unknown -> container.notifier.notifyDeleted(result.message)
                                DeletionResult.AlreadyHandled -> Unit
                            }
                        }
                    } else {
                        container.messages.save(m)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Falha ao guardar mensagem", e)
                }
            }
        }
    }

    private fun toRaw(n: Notification): RawNotification {
        val extras = n.extras
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val messages = style?.messages.orEmpty().map { msg ->
            RawMessage(
                sender = msg.person?.name?.toString(),
                text = msg.text?.toString(),
                timestamp = msg.timestamp,
            )
        }
        return RawNotification(
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            conversationTitle = style?.conversationTitle?.toString(),
            isGroupConversation = style?.isGroupConversation == true,
            messages = messages,
            postedAt = n.`when`.takeIf { it > 0 } ?: System.currentTimeMillis(),
            isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            category = n.category,
        )
    }
}
