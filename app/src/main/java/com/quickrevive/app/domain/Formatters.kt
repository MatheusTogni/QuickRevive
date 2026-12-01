package com.quickrevive.app.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
    private val locale = Locale("pt", "BR")

    fun time(millis: Long): String = SimpleDateFormat("HH:mm", locale).format(Date(millis))

    fun shortDateTime(millis: Long): String = SimpleDateFormat("dd/MM HH:mm", locale).format(Date(millis))

    /** "Hoje 14:02", "Ontem 09:10" ou "28/11 18:30". */
    fun relative(millis: Long, now: Long = System.currentTimeMillis()): String {
        val day = dayIndex(millis)
        val today = dayIndex(now)
        return when (today - day) {
            0L -> "Hoje ${time(millis)}"
            1L -> "Ontem ${time(millis)}"
            else -> shortDateTime(millis)
        }
    }

    /** Rótulo curto para a lista de conversas: "14:02", "Ontem" ou "28/11". */
    fun listStamp(millis: Long, now: Long = System.currentTimeMillis()): String {
        val diff = dayIndex(now) - dayIndex(millis)
        return when (diff) {
            0L -> time(millis)
            1L -> "Ontem"
            else -> SimpleDateFormat("dd/MM", locale).format(Date(millis))
        }
    }

    fun bytes(value: Long): String = when {
        value < 1024 -> "$value B"
        value < 1024 * 1024 -> String.format(locale, "%.1f KB", value / 1024.0)
        else -> String.format(locale, "%.1f MB", value / (1024.0 * 1024.0))
    }

    /** Dias desde a época no fuso do aparelho (acerta também na virada do ano). */
    private fun dayIndex(millis: Long): Long {
        val offset = TimeZone.getDefault().getOffset(millis)
        return Math.floorDiv(millis + offset, 24L * 60 * 60 * 1000)
    }
}
