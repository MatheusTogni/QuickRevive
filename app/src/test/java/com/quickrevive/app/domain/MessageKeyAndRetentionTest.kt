package com.quickrevive.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageKeyAndRetentionTest {

    @Test fun sameMessageGivesSameKey() {
        // O WhatsApp reenvia a notificação com as mensagens antigas: a chave precisa bater.
        val a = MessageKey.of("Ana", "Ana", 1_700_000_000_000, "oi")
        val b = MessageKey.of("Ana", "Ana", 1_700_000_000_000, "oi")
        assertEquals(a, b)
    }

    @Test fun keyIgnoresSurroundingSpaces() {
        assertEquals(MessageKey.of("Ana", "Ana", 1, "oi"), MessageKey.of(" Ana ", "Ana", 1, "oi "))
    }

    @Test fun differentFieldsGiveDifferentKeys() {
        val base = MessageKey.of("Grupo", "Ana", 1, "oi")
        assertNotEquals(base, MessageKey.of("Grupo", "Bia", 1, "oi"))
        assertNotEquals(base, MessageKey.of("Grupo", "Ana", 2, "oi"))
        assertNotEquals(base, MessageKey.of("Grupo", "Ana", 1, "olá"))
        assertNotEquals(base, MessageKey.of("Outro", "Ana", 1, "oi"))
    }

    @Test fun fieldsDoNotBleedIntoEachOther() {
        assertNotEquals(MessageKey.of("ab", "c", 1, "x"), MessageKey.of("a", "bc", 1, "x"))
    }

    @Test fun deletionKeyDiffersFromMessageKey() {
        assertNotEquals(MessageKey.of("Ana", "Ana", 1, "oi"), MessageKey.ofDeletion("Ana", "Ana", 1))
        assertEquals(MessageKey.ofDeletion("Ana", "Ana", 1), MessageKey.ofDeletion("Ana", "Ana", 1))
    }

    @Test fun retentionCutoff() {
        val now = 100L * 24 * 60 * 60 * 1000
        assertEquals(now - 30L * 24 * 60 * 60 * 1000, RetentionPolicy.cutoff(now, 30))
        assertNull(RetentionPolicy.cutoff(now, 0))
        assertEquals("Sempre", RetentionPolicy.label(0))
        assertEquals("7 dias", RetentionPolicy.label(7))
    }

    @Test fun mediaPlaceholders() {
        assertEquals(MessageKind.MEDIA, MediaPlaceholder.kindOf("📷 Foto"))
        assertEquals(MessageKind.MEDIA, MediaPlaceholder.kindOf("🎤 Mensagem de voz (0:12)"))
        assertEquals(MessageKind.MEDIA, MediaPlaceholder.kindOf("Figurinha"))
        assertEquals(MessageKind.MEDIA, MediaPlaceholder.kindOf("Sticker"))
        assertEquals(MessageKind.TEXT, MediaPlaceholder.kindOf("manda a foto depois"))
        assertEquals(MessageKind.TEXT, MediaPlaceholder.kindOf("oi"))
    }
}
