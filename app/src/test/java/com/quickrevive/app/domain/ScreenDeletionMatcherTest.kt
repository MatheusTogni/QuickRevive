package com.quickrevive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ScreenDeletionMatcherTest {

    private val zone = TimeZone.getTimeZone("America/Sao_Paulo")

    private fun at(hour: Int, minute: Int, second: Int = 0): Long =
        Calendar.getInstance(zone).apply {
            set(2026, Calendar.DECEMBER, 1, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test fun parsesTwentyFourAndTwelveHourClocks() {
        assertEquals(16 * 60 + 22, ScreenDeletionMatcher.parseTime("16:22"))
        assertEquals(16 * 60 + 22, ScreenDeletionMatcher.parseTime("4:22 PM"))
        assertEquals(16 * 60 + 22, ScreenDeletionMatcher.parseTime("4:22 p. m."))
        assertEquals(22, ScreenDeletionMatcher.parseTime("12:22 AM"))
        assertEquals(12 * 60 + 5, ScreenDeletionMatcher.parseTime("12:05 PM"))
        assertEquals(9 * 60 + 7, ScreenDeletionMatcher.parseTime("‎09:07"))
    }

    @Test fun ignoresTextsThatAreNotJustATime() {
        assertNull(ScreenDeletionMatcher.parseTime("visto por último hoje às 16:20"))
        assertNull(ScreenDeletionMatcher.parseTime("25:10"))
        assertNull(ScreenDeletionMatcher.parseTime("16:75"))
        assertNull(ScreenDeletionMatcher.parseTime("Mensagem"))
        assertNull(ScreenDeletionMatcher.parseTime(null))
    }

    @Test fun deletedBubbleWithSameTimeConfirmsTheThreeMessagesOfTheReport() {
        val pending = listOf(
            PendingCandidate(1, at(16, 19, 10), "por enquanto"),
            PendingCandidate(2, at(16, 22, 5), "É o hackerman"),
            PendingCandidate(3, at(16, 22, 40), "N tem como"),
        )
        val bubbles = listOf(
            ScreenBubble("Mensagem apagada", 16 * 60 + 19),
            ScreenBubble("Mensagem apagada", 16 * 60 + 22),
            ScreenBubble("Esta mensagem foi apagada", 16 * 60 + 22),
        )
        val verdict = ScreenDeletionMatcher.match(pending, bubbles, zone)
        assertEquals(listOf(1L, 2L, 3L), verdict.confirmDeleted.sorted())
        assertEquals(emptyList<Long>(), verdict.stillThere)
    }

    @Test fun messageStillOnScreenWasOnlyRead() {
        val pending = listOf(PendingCandidate(1, at(10, 0), "bom dia"))
        val verdict = ScreenDeletionMatcher.match(pending, listOf(ScreenBubble("Bom dia", 10 * 60)), zone)
        assertEquals(emptyList<Long>(), verdict.confirmDeleted)
        assertEquals(listOf(1L), verdict.stillThere)
    }

    @Test fun sameMinuteKeepsTheVisibleOneAndConfirmsTheOther() {
        val pending = listOf(
            PendingCandidate(1, at(16, 22), "É o hackerman"),
            PendingCandidate(2, at(16, 22), "N tem como"),
        )
        val bubbles = listOf(
            ScreenBubble("É o hackerman", 16 * 60 + 22),
            ScreenBubble("Esta mensagem foi apagada", 16 * 60 + 22),
        )
        val verdict = ScreenDeletionMatcher.match(pending, bubbles, zone)
        assertEquals(listOf(2L), verdict.confirmDeleted)
        assertEquals(listOf(1L), verdict.stillThere)
    }

    @Test fun moreCandidatesThanDeletedBubblesIsAmbiguousAndWaits() {
        val pending = listOf(
            PendingCandidate(1, at(16, 22), "a"),
            PendingCandidate(2, at(16, 22), "b"),
        )
        val verdict = ScreenDeletionMatcher.match(pending, listOf(ScreenBubble("Esta mensagem foi apagada", 16 * 60 + 22)), zone)
        assertEquals(emptyList<Long>(), verdict.confirmDeleted)
        assertEquals(emptyList<Long>(), verdict.stillThere)
    }

    @Test fun deletedBubbleAtAnotherTimeDoesNotConfirm() {
        val pending = listOf(PendingCandidate(1, at(16, 22), "oi"))
        val verdict = ScreenDeletionMatcher.match(pending, listOf(ScreenBubble("Esta mensagem foi apagada", 16 * 60 + 21)), zone)
        assertEquals(emptyList<Long>(), verdict.confirmDeleted)
    }

    @Test fun ownDeletionNoticeIsNotSomeoneElsesDeletion() {
        val pending = listOf(PendingCandidate(1, at(16, 22), "oi"))
        val verdict = ScreenDeletionMatcher.match(pending, listOf(ScreenBubble("Você apagou esta mensagem", 16 * 60 + 22)), zone)
        assertEquals(emptyList<Long>(), verdict.confirmDeleted)
    }
}
