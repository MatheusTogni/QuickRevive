package com.quickrevive.app.domain

import java.text.Normalizer

/**
 * Deixa nomes de conversa e de contato num formato único. O WhatsApp às vezes manda o mesmo nome
 * com caracteres invisíveis de direção de texto (U+2068, U+202A, U+200E…) ou com o acento codificado
 * de outro jeito; sem isso o mesmo grupo aparece como duas conversas.
 */
object Names {
    private const val ZWJ = '‍' // junta emojis compostos (👨‍👩‍👧); precisa ficar

    /**
     * Marcas de direção e espaços de largura zero, listadas explicitamente porque tabelas Unicode
     * antigas não classificam U+2066–2069 como FORMAT.
     */
    private val invisible = setOf(
        '​', '‌', '‎', '‏', '؜', '﻿',
        '‪', '‫', '‬', '‭', '‮',
        '⁦', '⁧', '⁨', '⁩',
    )

    fun clean(raw: String?): String? {
        if (raw == null) return null
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        val sb = StringBuilder(nfc.length)
        for (c in nfc) {
            if (c in invisible || (c != ZWJ && Character.getType(c) == Character.FORMAT.toInt())) continue
            sb.append(if (Character.isWhitespace(c) || Character.isSpaceChar(c)) ' ' else c)
        }
        return sb.toString().replace(Regex(" {2,}"), " ").trim().takeIf { it.isNotEmpty() }
    }
}

/**
 * Notificação de resposta: o WhatsApp mostra "↳ Você recebeu uma resposta" como se fosse o remetente,
 * e o texto vem como "lucas: 💟 Enviou uma figurinha". Aqui separamos o remetente de verdade.
 */
object ReplyNotice {
    const val UNKNOWN = "Desconhecido"

    private val phrases = listOf(
        "você recebeu uma resposta", "voce recebeu uma resposta", "recebeu uma resposta",
        "you received a reply", "you got a reply", "replied to you",
        "recibiste una respuesta", "has recibido una respuesta",
    )

    private fun stripArrow(s: String) = s.trimStart('↳', '↪', '⤷', ' ').trim()

    fun isReplyLabel(text: String?): Boolean {
        if (text == null) return false
        val t = stripArrow(text).lowercase().trimEnd(':', ' ')
        return phrases.any { t == it }
    }

    /** Tira o prefixo "↳ Você recebeu uma resposta:" do começo do texto, se houver. */
    private fun stripPrefix(text: String): String {
        val t = stripArrow(text)
        val lower = t.lowercase()
        for (p in phrases) {
            if (lower.startsWith(p)) return t.substring(p.length).trimStart(':', ' ')
        }
        return text
    }

    /**
     * Corrige remetente e texto quando a mensagem é uma notificação de resposta.
     * Retorna o par original se não for o caso.
     */
    fun fix(sender: String, text: String): Pair<String, String> {
        val senderIsLabel = isReplyLabel(sender)
        val body = stripPrefix(text)
        if (!senderIsLabel && body == text) return sender to text

        val colon = body.indexOf(": ")
        if (colon in 1..60) {
            val realSender = Names.clean(body.substring(0, colon))
            val realText = body.substring(colon + 2).trim()
            if (realSender != null && realText.isNotEmpty()) return realSender to realText
        }
        return (if (senderIsLabel) UNKNOWN else sender) to body
    }
}
