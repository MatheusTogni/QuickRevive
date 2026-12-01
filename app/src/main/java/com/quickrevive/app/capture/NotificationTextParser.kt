package com.quickrevive.app.capture

import com.quickrevive.app.domain.MessageKind
import com.quickrevive.app.domain.MediaPlaceholder

/** Uma mensagem dentro de uma notificação, já sem nenhum tipo do Android (testável na JVM). */
data class RawMessage(
    /** Remetente; null quando a mensagem é do próprio usuário (resposta pela notificação). */
    val sender: String?,
    val text: String?,
    val timestamp: Long,
)

/** O que interessa de uma notificação do WhatsApp, extraído pelo serviço. */
data class RawNotification(
    val title: String?,
    val text: String?,
    val conversationTitle: String?,
    val isGroupConversation: Boolean,
    /** Mensagens do MessagingStyle; vazio quando a notificação não usa esse estilo. */
    val messages: List<RawMessage>,
    /** `Notification.when`: horário da notificação, usado quando não há MessagingStyle. */
    val postedAt: Long,
    val isGroupSummary: Boolean,
    val category: String? = null,
)

/** Mensagem pronta para guardar. */
data class ParsedMessage(
    val chat: String,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val isGroup: Boolean,
    val kind: MessageKind,
)

/**
 * Converte o conteúdo bruto de uma notificação do WhatsApp em mensagens.
 * Ignora resumos ("3 mensagens de 2 conversas"), chamadas e avisos do próprio WhatsApp.
 */
object NotificationTextParser {

    /** "Grupo (3 mensagens)" → "Grupo". */
    private val countSuffix = Regex("""\s*\(\d+\s+(mensagens|mensagem|messages|message|mensajes|mensaje)\)\s*$""", RegexOption.IGNORE_CASE)

    /** "5 mensagens de 3 conversas", "12 new messages", "2 mensajes nuevos"… */
    private val summaryText = Regex(
        """^\d+\s+(novas\s+)?(mensagens|mensagem|new\s+messages|messages|message|mensajes|mensaje)(\s+(novas|nuevos|nuevas))?(\s+(de|from|in|en)\s+\d+\s+(conversas|chats|conversaciones))?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    // Só frases inteiras e específicas: um prefixo curto ("chamando") descartaria mensagens de verdade.
    // Chamadas em si já são filtradas pela categoria da notificação.
    private val systemTexts = listOf(
        "verificando novas mensagens", "checking for new messages", "buscando mensajes nuevos",
        "whatsapp web está ativo", "whatsapp web is currently active", "whatsapp web está activo",
        "chamada de voz perdida", "chamada de vídeo perdida", "missed voice call", "missed video call",
        "llamada perdida", "videollamada perdida",
    )

    private val systemTitles = setOf("whatsapp", "você", "you", "tú")

    fun parse(n: RawNotification): List<ParsedMessage> {
        if (n.isGroupSummary) return emptyList()
        if (n.category == "call" || n.category == "missed_call" || n.category == "progress") return emptyList()

        return if (n.messages.isNotEmpty()) fromMessagingStyle(n) else fromPlainText(n)
    }

    private fun fromMessagingStyle(n: RawNotification): List<ParsedMessage> {
        val conversation = cleanTitle(n.conversationTitle)
        val title = cleanTitle(n.title)
        return n.messages.mapNotNull { m ->
            val sender = m.sender?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val text = m.text?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (isSystemText(text)) return@mapNotNull null
            val isGroup = n.isGroupConversation && conversation != null
            // Conversa individual: o nome do contato é o próprio remetente.
            val chat = if (isGroup) conversation!! else (conversation ?: title ?: sender)
            if (chat.lowercase() in systemTitles) return@mapNotNull null
            ParsedMessage(chat, sender, text, m.timestamp, isGroup, MediaPlaceholder.kindOf(text))
        }
    }

    private fun fromPlainText(n: RawNotification): List<ParsedMessage> {
        val title = cleanTitle(n.title) ?: return emptyList()
        val text = n.text?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        if (title.lowercase() in systemTitles) return emptyList()
        if (summaryText.matches(text) || isSystemText(text)) return emptyList()

        // Grupos sem MessagingStyle: título "Grupo: Fulano" ou "Fulano @ Grupo".
        val colon = title.indexOf(": ")
        val at = title.indexOf(" @ ")
        return when {
            at > 0 -> {
                val sender = title.substring(0, at).trim()
                val group = title.substring(at + 3).trim()
                listOf(ParsedMessage(group, sender, text, n.postedAt, true, MediaPlaceholder.kindOf(text)))
            }
            colon > 0 -> {
                val group = title.substring(0, colon).trim()
                val sender = title.substring(colon + 2).trim()
                listOf(ParsedMessage(group, sender, text, n.postedAt, true, MediaPlaceholder.kindOf(text)))
            }
            else -> listOf(ParsedMessage(title, title, text, n.postedAt, false, MediaPlaceholder.kindOf(text)))
        }
    }

    fun cleanTitle(raw: String?): String? =
        raw?.replace(countSuffix, "")?.trim()?.takeIf { it.isNotEmpty() }

    fun isSystemText(text: String): Boolean {
        val t = text.lowercase().trim()
        if (summaryText.matches(t)) return true
        return systemTexts.any { t.startsWith(it) }
    }
}
