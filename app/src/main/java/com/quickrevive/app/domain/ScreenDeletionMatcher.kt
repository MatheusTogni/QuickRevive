package com.quickrevive.app.domain

import java.util.Calendar
import java.util.TimeZone

/** Um balão visível na conversa aberta no WhatsApp: texto e horário (minuto do dia, 0..1439). */
data class ScreenBubble(val text: String, val minuteOfDay: Int)

/** Mensagem guardada que pode ter sido apagada (a notificação dela sumiu) e espera confirmação. */
data class PendingCandidate(val id: Long, val postedAt: Long, val text: String?)

/** O que fazer com as pendentes depois de olhar a tela. */
data class ScreenVerdict(val confirmDeleted: List<Long>, val stillThere: List<Long>)

/**
 * Confirma exclusões olhando a conversa aberta no WhatsApp. O WhatsApp só remove a notificação
 * quando alguém apaga uma mensagem, e remove do mesmo jeito quando a conversa é lida; por isso a
 * notificação removida só deixa a mensagem pendente, e a confirmação vem daqui:
 *
 * - um balão "Mensagem apagada" com o mesmo horário (hh:mm) da pendente → apagada;
 * - um balão com o mesmo texto e o mesmo horário → continua lá (foi só lida).
 *
 * Quando há mais pendentes num minuto do que balões apagados, não dá para saber qual foi: nada é
 * marcado e elas continuam pendentes até a tela mostrar mais (rolar a conversa, por exemplo).
 */
object ScreenDeletionMatcher {

    /** "16:22", "4:22 PM", "4:22 p. m.", "16h22". */
    private val timeRegex = Regex("""^(\d{1,2})\s*[:h.]\s*(\d{2})\s*(?:([aApP])\.?\s*[mM]\.?)?$""")

    /** Lê o horário de um balão; null se o texto não for só um horário. */
    fun parseTime(text: String?): Int? {
        val m = timeRegex.matchEntire(Names.clean(text) ?: return null) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toInt()
        if (minute > 59) return null
        when (m.groupValues[3].lowercase()) {
            "a" -> { if (hour !in 1..12) return null; if (hour == 12) hour = 0 }
            "p" -> { if (hour !in 1..12) return null; if (hour != 12) hour += 12 }
            else -> if (hour > 23) return null
        }
        return hour * 60 + minute
    }

    fun minuteOfDay(timestamp: Long, zone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(zone).apply { timeInMillis = timestamp }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun match(
        pending: List<PendingCandidate>,
        bubbles: List<ScreenBubble>,
        zone: TimeZone = TimeZone.getDefault(),
    ): ScreenVerdict {
        if (pending.isEmpty() || bubbles.isEmpty()) return ScreenVerdict(emptyList(), emptyList())

        val deletedPerMinute = bubbles.filter { DeletionDetector.isDeletionText(it.text) }
            .groupingBy { it.minuteOfDay }.eachCount()
        val normal = bubbles.filterNot { DeletionDetector.isDeletionText(it.text) }
            .map { normalize(it.text) to it.minuteOfDay }.toSet()

        val stillThere = mutableListOf<Long>()
        val unresolved = mutableListOf<Pair<PendingCandidate, Int>>()
        for (p in pending) {
            val minute = minuteOfDay(p.postedAt, zone)
            val text = p.text?.let(::normalize)
            if (text != null && (text to minute) in normal) stillThere += p.id else unresolved += p to minute
        }

        val confirm = unresolved.groupBy({ it.second }, { it.first })
            .flatMap { (minute, candidates) ->
                val deleted = deletedPerMinute[minute] ?: 0
                if (deleted > 0 && candidates.size <= deleted) candidates.map { it.id } else emptyList()
            }
        return ScreenVerdict(confirm, stillThere)
    }

    private fun normalize(text: String): String = (Names.clean(text) ?: "").lowercase()
}
