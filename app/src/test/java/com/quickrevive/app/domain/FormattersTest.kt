package com.quickrevive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FormattersTest {
    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    @Test fun relativeToday() {
        val now = at(2026, 12, 1, 18, 0)
        assertEquals("Hoje 14:02", Formatters.relative(at(2026, 12, 1, 14, 2), now))
    }

    @Test fun relativeYesterdayAcrossNewYear() {
        val now = at(2027, 1, 1, 8, 0)
        assertEquals("Ontem 23:50", Formatters.relative(at(2026, 12, 31, 23, 50), now))
    }

    @Test fun relativeOlder() {
        val now = at(2026, 12, 1, 18, 0)
        assertEquals("28/11 18:30", Formatters.relative(at(2026, 11, 28, 18, 30), now))
    }

    @Test fun listStamp() {
        val now = at(2026, 12, 1, 18, 0)
        assertEquals("09:05", Formatters.listStamp(at(2026, 12, 1, 9, 5), now))
        assertEquals("Ontem", Formatters.listStamp(at(2026, 11, 30, 9, 5), now))
        assertEquals("15/11", Formatters.listStamp(at(2026, 11, 15, 9, 5), now))
    }

    @Test fun bytes() {
        assertEquals("512 B", Formatters.bytes(512))
        assertTrue(Formatters.bytes(2 * 1024 * 1024).endsWith("MB"))
    }
}
