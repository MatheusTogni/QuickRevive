package com.quickrevive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletionDetectorTest {

    @Test fun recognizesDeletionTextInThreeLanguages() {
        assertTrue(DeletionDetector.isDeletionText("Esta mensagem foi apagada"))
        assertTrue(DeletionDetector.isDeletionText("This message was deleted"))
        assertTrue(DeletionDetector.isDeletionText("Se eliminó este mensaje"))
    }

    @Test fun ignoresIconsItalicAndPunctuation() {
        assertTrue(DeletionDetector.isDeletionText("🚫 Esta mensagem foi apagada"))
        assertTrue(DeletionDetector.isDeletionText("_Esta mensagem foi apagada_"))
        assertTrue(DeletionDetector.isDeletionText("  This message was deleted. "))
        assertTrue(DeletionDetector.isDeletionText("ESTA MENSAGEM FOI APAGADA"))
    }

    @Test fun normalMessagesAreNotDeletions() {
        assertFalse(DeletionDetector.isDeletionText(null))
        assertFalse(DeletionDetector.isDeletionText(""))
        assertFalse(DeletionDetector.isDeletionText("Esta mensagem foi apagada sem querer, foi mal"))
        assertFalse(DeletionDetector.isDeletionText("oi, tudo bem?"))
    }

    @Test fun picksMessageWithSameTimestamp() {
        val candidates = listOf(Candidate(1, 1_000_000), Candidate(2, 2_000_000), Candidate(3, 3_000_000))
        assertEquals(2L, DeletionDetector.pickTarget(candidates, 2_000_000)?.id)
    }

    @Test fun toleratesSmallTimestampDifference() {
        val candidates = listOf(Candidate(1, 1_000_000), Candidate(2, 2_001_500))
        assertEquals(2L, DeletionDetector.pickTarget(candidates, 2_000_000)?.id)
    }

    @Test fun fallsBackToLatestMessageBeforeDeletion() {
        val candidates = listOf(Candidate(1, 1_000_000), Candidate(2, 5_000_000), Candidate(3, 50_000_000))
        // Nenhuma no mesmo horário: escolhe a mais recente que chegou até a exclusão (não a do futuro).
        assertEquals(2L, DeletionDetector.pickTarget(candidates, 10_000_000)?.id)
    }

    @Test fun fallbackRespectsWindow() {
        val old = 10_000_000L
        val deletion = old + DeletionDetector.FALLBACK_WINDOW_MS + 60_000
        assertNull(DeletionDetector.pickTarget(listOf(Candidate(1, old)), deletion))
    }

    @Test fun noCandidatesMeansNoTarget() {
        assertNull(DeletionDetector.pickTarget(emptyList(), 1_000))
    }
}
