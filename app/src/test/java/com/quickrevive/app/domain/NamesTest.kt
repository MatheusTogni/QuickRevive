package com.quickrevive.app.domain

import com.quickrevive.app.capture.NotificationTextParser
import com.quickrevive.app.capture.RawMessage
import com.quickrevive.app.capture.RawNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {

    @Test fun removesInvisibleDirectionMarks() {
        assertEquals("As Cinco Pirâmides", Names.clean("⁨As Cinco Pirâmides⁩"))
        assertEquals("As Cinco Pirâmides", Names.clean("‪As Cinco Pirâmides‬"))
        assertEquals("Ana", Names.clean("‎Ana‏"))
    }

    @Test fun unifiesAccentEncoding() {
        // "â" decomposto (a + acento combinante) vira o mesmo "â" composto.
        assertEquals("As Cinco Pirâmides", Names.clean("As Cinco Pirâmides"))
    }

    @Test fun collapsesSpacesAndKeepsEmojiJoiner() {
        assertEquals("Ana Paula", Names.clean("  Ana   Paula "))
        assertEquals("Família 👨‍👩‍👧", Names.clean("Família 👨‍👩‍👧"))
    }

    @Test fun replyLabel() {
        assertTrue(ReplyNotice.isReplyLabel("↳ Você recebeu uma resposta"))
        assertTrue(ReplyNotice.isReplyLabel("Você recebeu uma resposta:"))
        assertFalse(ReplyNotice.isReplyLabel("lucas"))
    }

    @Test fun replyFixFromSenderLabel() {
        assertEquals("lucas" to "💟 Enviou uma figurinha", ReplyNotice.fix("↳ Você recebeu uma resposta", "lucas: 💟 Enviou uma figurinha"))
    }

    @Test fun replyFixFromTextPrefix() {
        assertEquals("lucas" to "oi", ReplyNotice.fix("Grupo", "↳ Você recebeu uma resposta: lucas: oi"))
    }

    @Test fun normalMessageUntouched() {
        assertEquals("Ana" to "olha isso: link", ReplyNotice.fix("Ana", "olha isso: link"))
    }

    @Test fun sameGroupWithInvisibleMarksBecomesOneChat() {
        val a = NotificationTextParser.parse(
            RawNotification("x", null, "As Cinco Pirâmides", true, listOf(RawMessage("Gabriel", "💟 Enviou uma figurinha", 1)), 1, false)
        ).single()
        val b = NotificationTextParser.parse(
            RawNotification("x", null, "⁨As Cinco Pirâmides⁩ (2 mensagens)", true, listOf(RawMessage("↳ Você recebeu uma resposta", "lucas: 💟 Enviou uma figurinha", 2)), 2, false)
        ).single()
        assertEquals(a.chat, b.chat)
        assertEquals("lucas", b.sender)
        assertEquals("💟 Enviou uma figurinha", b.text)
    }

    @Test fun replyInPrivateChatWithoutNameUsesContact() {
        val m = NotificationTextParser.parse(
            RawNotification("Ana", null, null, false, listOf(RawMessage("↳ Você recebeu uma resposta", "beleza", 1)), 1, false)
        ).single()
        assertEquals("Ana", m.chat)
        assertEquals("Ana", m.sender)
        assertEquals("beleza", m.text)
    }
}
