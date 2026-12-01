package com.quickrevive.app.domain

import java.text.Normalizer

/** O mínimo de uma mensagem guardada que o detector precisa para escolher a original. */
data class Candidate(val id: Long, val postedAt: Long)

/**
 * Quando alguém apaga uma mensagem, o WhatsApp troca o texto dela na notificação por
 * "Esta mensagem foi apagada". Este objeto reconhece esse texto e escolhe qual mensagem guardada
 * era a original.
 */
object DeletionDetector {
    /** Tolerância para considerar o mesmo horário (o WhatsApp às vezes arredonda). */
    const val SAME_TIME_TOLERANCE_MS = 2_000L

    /** Janela de busca no plano B: o WhatsApp permite apagar para todos por cerca de 2 dias. */
    const val FALLBACK_WINDOW_MS = 3L * 24 * 60 * 60 * 1000

    private val deletionTexts = setOf(
        // português
        "esta mensagem foi apagada",
        "essa mensagem foi apagada",
        "mensagem apagada",
        "esta mensagem foi eliminada",
        "mensagem eliminada",
        // inglês
        "this message was deleted",
        "message deleted",
        // espanhol
        "se eliminó este mensaje",
        "este mensaje fue eliminado",
        "mensaje eliminado",
    )

    fun isDeletionText(text: String?): Boolean {
        if (text == null) return false
        val t = normalize(text)
        return t in deletionTexts
    }

    /**
     * Escolhe a mensagem apagada entre as [candidates] (mesma conversa, mesmo remetente, ainda não
     * apagadas). Primeiro procura uma com o mesmo horário; se não houver, pega a mais recente que
     * chegou até o horário da exclusão, dentro da janela. Retorna null se nada servir.
     */
    fun pickTarget(candidates: List<Candidate>, deletionTimestamp: Long): Candidate? {
        if (candidates.isEmpty()) return null
        val sameTime = candidates
            .filter { kotlin.math.abs(it.postedAt - deletionTimestamp) <= SAME_TIME_TOLERANCE_MS }
            .minByOrNull { kotlin.math.abs(it.postedAt - deletionTimestamp) }
        if (sameTime != null) return sameTime

        val from = deletionTimestamp - FALLBACK_WINDOW_MS
        return candidates
            .filter { it.postedAt in from..(deletionTimestamp + SAME_TIME_TOLERANCE_MS) }
            .maxByOrNull { it.postedAt }
    }

    private fun normalize(text: String): String {
        // Tira emoji/ícone (🚫, ⊘), pontuação final e itálico do WhatsApp (_texto_).
        val noMarks = text.trim().trim('_', '*', '.', ' ')
        val letters = noMarks.dropWhile { !it.isLetter() }.trim().trim('_', '*', '.', ' ')
        return Normalizer.normalize(letters.lowercase(), Normalizer.Form.NFC)
    }
}
