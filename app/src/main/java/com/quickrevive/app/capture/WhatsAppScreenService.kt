package com.quickrevive.app.capture

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.quickrevive.app.QuickReviveApp
import com.quickrevive.app.domain.Names
import com.quickrevive.app.domain.ScreenBubble
import com.quickrevive.app.domain.ScreenDeletionMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Confirma exclusões olhando a conversa aberta no WhatsApp. Só lê a tela quando existe mensagem
 * pendente (notificação que sumiu sem aviso) e só no WhatsApp (`packageNames` no XML do serviço).
 * Não guarda nada do que lê: só compara os balões com as pendentes daquela conversa.
 */
class WhatsAppScreenService : AccessibilityService() {

    companion object {
        private const val TAG = "QuickRevive"
        private const val TITLE_ID = "com.whatsapp:id/conversation_contact_name"
        private const val MIN_INTERVAL_MS = 700L
        private const val MAX_NODES = 2_000
        private const val MAX_DEPTH = 40
        /** Quantos níveis subir a partir de um texto procurando o horário do mesmo balão. */
        private const val BUBBLE_LEVELS = 4

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?: return false
            val me = ComponentName(context, WhatsAppScreenService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val container get() = (application as QuickReviveApp).container
    private val handler = Handler(Looper.getMainLooper())
    private var lastRun = 0L
    private var scheduled = false

    /** Conversas com pendentes, mantidas em memória para não ler a tela à toa. */
    @Volatile private var pendingChats: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        scope.launch {
            container.messages.pendingChats.collect { chats -> pendingChats = chats.toSet() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() != WhatsAppListenerService.WHATSAPP) return
        if (pendingChats.isEmpty() || scheduled) return
        val wait = (lastRun + MIN_INTERVAL_MS - System.currentTimeMillis()).coerceAtLeast(0)
        scheduled = true
        handler.postDelayed({
            scheduled = false
            lastRun = System.currentTimeMillis()
            inspect()
        }, wait)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        super.onDestroy()
    }

    private fun inspect() {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        if (root.packageName?.toString() != WhatsAppListenerService.WHATSAPP) return
        val chats = pendingChats
        val snapshot = try {
            readScreen(root, chats)
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao ler a tela do WhatsApp", e)
            null
        } ?: return

        scope.launch {
            try {
                val confirmed = container.messages.applyScreen(snapshot.first, snapshot.second)
                if (confirmed.isNotEmpty() && container.settings.deletedAlerts.first()) {
                    confirmed.forEach { container.notifier.notifyDeleted(it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Falha ao confirmar mensagens apagadas", e)
            }
        }
    }

    /** Conversa aberta (se for uma das pendentes) e os balões com horário que estão na tela. */
    private fun readScreen(root: AccessibilityNodeInfo, chats: Set<String>): Pair<String, List<ScreenBubble>>? {
        val nodes = ArrayList<AccessibilityNodeInfo>()
        collect(root, 0, nodes)
        // Tela de conversa tem a caixa de digitar; a lista de conversas e as outras telas não.
        if (nodes.none { it.isEditable }) return null

        val chat = findChat(root, nodes, chats) ?: return null

        val bubbles = nodes.mapNotNull { node ->
            val text = node.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (node.isEditable || ScreenDeletionMatcher.parseTime(text) != null) return@mapNotNull null
            val minute = bubbleTime(node) ?: return@mapNotNull null
            ScreenBubble(text, minute)
        }
        return if (bubbles.isEmpty()) null else chat to bubbles
    }

    /**
     * Nome da conversa aberta, entre as que têm pendentes. Primeiro pelo id do título do WhatsApp;
     * se ele mudar de nome, pelo texto que está no topo da tela (precisa ser uma conversa só).
     */
    private fun findChat(root: AccessibilityNodeInfo, nodes: List<AccessibilityNodeInfo>, chats: Set<String>): String? {
        val byName = chats.associateBy { it.lowercase() }
        fun match(text: CharSequence?): String? = Names.clean(text?.toString())?.lowercase()?.let(byName::get)

        runCatching { root.findAccessibilityNodeInfosByViewId(TITLE_ID) }.getOrNull()
            ?.firstNotNullOfOrNull { match(it.text) }
            ?.let { return it }

        val screen = Rect().also { root.getBoundsInScreen(it) }
        val topLimit = screen.top + screen.height() * 0.15
        val bounds = Rect()
        val found = nodes.mapNotNull { node ->
            node.getBoundsInScreen(bounds)
            if (bounds.top > topLimit) null else match(node.text)
        }.toSet()
        return found.singleOrNull()
    }

    /** Horário do balão de [node]: sobe até achar um nível com exatamente um horário embaixo. */
    private fun bubbleTime(node: AccessibilityNodeInfo): Int? {
        var current: AccessibilityNodeInfo? = node.parent
        repeat(BUBBLE_LEVELS) {
            val level = current ?: return null
            val times = ArrayList<Int>()
            findTimes(level, 0, times)
            when {
                times.size == 1 -> return times[0]
                times.size > 1 -> return null // já pegou mais de um balão
            }
            current = level.parent
        }
        return null
    }

    private fun findTimes(node: AccessibilityNodeInfo, depth: Int, out: MutableList<Int>) {
        if (depth > 6 || out.size > 1) return
        ScreenDeletionMatcher.parseTime(node.text?.toString())?.let { out += it }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findTimes(child, depth + 1, out)
        }
    }

    private fun collect(node: AccessibilityNodeInfo, depth: Int, out: MutableList<AccessibilityNodeInfo>) {
        if (depth > MAX_DEPTH || out.size >= MAX_NODES) return
        out += node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, depth + 1, out)
        }
    }
}
