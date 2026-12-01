package com.quickrevive.app.domain

enum class MessageKind {
    /** Texto normal. */
    TEXT,
    /** Rótulo de mídia ("📷 Foto", "🎤 Mensagem de voz"…). Só o rótulo é guardado, nunca o arquivo. */
    MEDIA,
    /** Apagada antes de o app conseguir guardar o conteúdo original. */
    UNKNOWN;

    companion object {
        fun from(name: String): MessageKind = entries.firstOrNull { it.name == name } ?: TEXT
    }
}

/** Reconhece os rótulos que o WhatsApp põe na notificação no lugar de uma mídia. */
object MediaPlaceholder {
    private val mediaEmojis = listOf("📷", "📹", "🎥", "🎤", "🎙", "🎵", "🎶", "📄", "📎", "📍", "👤", "📊", "🖼", "👾", "🎞")

    private val mediaWords = setOf(
        "foto", "photo", "imagen", "vídeo", "video", "áudio", "audio", "gif",
        "figurinha", "sticker", "sticker animado", "figurinha animada",
        "mensagem de voz", "voice message", "mensaje de voz",
        "documento", "document", "localização", "location", "ubicación",
        "contato", "contact", "contacto", "localização em tempo real", "live location",
        "enquete", "poll", "encuesta", "visualização única", "view once",
    )

    fun kindOf(text: String): MessageKind {
        val t = text.trim()
        if (mediaEmojis.any { t.startsWith(it) }) return MessageKind.MEDIA
        val words = t.lowercase().removeSuffix(".")
        return if (words in mediaWords) MessageKind.MEDIA else MessageKind.TEXT
    }
}
