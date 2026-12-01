package com.quickrevive.app.domain

import java.security.MessageDigest

/**
 * Chave de deduplicação. O WhatsApp reenvia a notificação inteira (com as mensagens anteriores)
 * a cada mensagem nova; sem esta chave a mesma mensagem seria gravada várias vezes.
 */
object MessageKey {
    /** Marcador usado na chave do evento "apagada", para não confundir com uma mensagem de texto. */
    const val DELETION_MARKER = "\u0000deleted"

    fun of(chat: String, sender: String, timestamp: Long, text: String): String {
        val raw = listOf(chat.trim(), sender.trim(), timestamp.toString(), text.trim()).joinToString("\u0001")
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(40)
    }

    fun ofDeletion(chat: String, sender: String, timestamp: Long): String = of(chat, sender, timestamp, DELETION_MARKER)
}
