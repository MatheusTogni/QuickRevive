package com.quickrevive.app.domain

/** Quanto tempo guardar as mensagens comuns. As apagadas ficam até o usuário limpar. */
object RetentionPolicy {
    /** Opções mostradas em Ajustes; 0 = guardar para sempre. */
    val OPTIONS = listOf(7, 30, 90, 0)
    const val DEFAULT_DAYS = 30

    /** Horário de corte: mensagens comuns capturadas antes disso são removidas. Null = não remover. */
    fun cutoff(now: Long, days: Int): Long? =
        if (days <= 0) null else now - days * 24L * 60 * 60 * 1000

    fun label(days: Int): String = if (days <= 0) "Sempre" else "$days dias"
}
