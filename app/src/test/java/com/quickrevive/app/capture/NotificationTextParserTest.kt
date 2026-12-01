package com.quickrevive.app.capture

import com.quickrevive.app.domain.MessageKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationTextParserTest {

    private fun raw(
        title: String? = null,
        text: String? = null,
        conversation: String? = null,
        group: Boolean = false,
        messages: List<RawMessage> = emptyList(),
        summary: Boolean = false,
        category: String? = null,
    ) = RawNotification(title, text, conversation, group, messages, postedAt = 42L, isGroupSummary = summary, category = category)

    @Test fun individualChatWithMessagingStyle() {
        val out = NotificationTextParser.parse(
            raw(title = "Ana", messages = listOf(RawMessage("Ana", "oi", 10), RawMessage("Ana", "tudo bem?", 20)))
        )
        assertEquals(2, out.size)
        assertEquals("Ana", out[0].chat)
        assertEquals("Ana", out[0].sender)
        assertEquals("oi", out[0].text)
        assertEquals(10L, out[0].timestamp)
        assertFalse(out[0].isGroup)
    }

    @Test fun groupChatUsesConversationTitleWithoutCounter() {
        val out = NotificationTextParser.parse(
            raw(
                title = "Família",
                conversation = "Família (3 mensagens)",
                group = true,
                messages = listOf(RawMessage("Bia", "chegando", 5), RawMessage("Caio", "📷 Foto", 6)),
            )
        )
        assertEquals(2, out.size)
        assertTrue(out.all { it.chat == "Família" && it.isGroup })
        assertEquals("Bia", out[0].sender)
        assertEquals(MessageKind.MEDIA, out[1].kind)
    }

    @Test fun skipsOwnRepliesAndEmptyTexts() {
        val out = NotificationTextParser.parse(
            raw(title = "Ana", messages = listOf(RawMessage(null, "minha resposta", 1), RawMessage("Ana", "  ", 2), RawMessage("Ana", "ok", 3)))
        )
        assertEquals(listOf("ok"), out.map { it.text })
    }

    @Test fun skipsGroupSummaryAndCalls() {
        assertTrue(NotificationTextParser.parse(raw(title = "WhatsApp", text = "5 mensagens de 3 conversas", summary = true)).isEmpty())
        assertTrue(NotificationTextParser.parse(raw(title = "Ana", text = "Chamada de voz", category = "call")).isEmpty())
    }

    @Test fun skipsSummaryAndSystemTextsWithoutStyle() {
        assertTrue(NotificationTextParser.parse(raw(title = "WhatsApp", text = "5 mensagens de 3 conversas")).isEmpty())
        assertTrue(NotificationTextParser.parse(raw(title = "Ana", text = "12 new messages")).isEmpty())
        assertTrue(NotificationTextParser.parse(raw(title = "WhatsApp", text = "Verificando novas mensagens")).isEmpty())
    }

    @Test fun plainTextIndividual() {
        val out = NotificationTextParser.parse(raw(title = "Ana (2 mensagens)", text = "cadê você?"))
        assertEquals(1, out.size)
        assertEquals("Ana", out[0].chat)
        assertEquals("Ana", out[0].sender)
        assertEquals(42L, out[0].timestamp)
    }

    @Test fun plainTextGroupFormats() {
        val colon = NotificationTextParser.parse(raw(title = "Trabalho: Bia", text = "reunião 15h")).single()
        assertEquals("Trabalho", colon.chat)
        assertEquals("Bia", colon.sender)
        assertTrue(colon.isGroup)

        val at = NotificationTextParser.parse(raw(title = "Bia @ Trabalho", text = "reunião 15h")).single()
        assertEquals("Trabalho", at.chat)
        assertEquals("Bia", at.sender)
    }

    @Test fun deletionNoticeIsKeptForTheDetector() {
        val out = NotificationTextParser.parse(
            raw(title = "Ana", messages = listOf(RawMessage("Ana", "🚫 Esta mensagem foi apagada", 10)))
        )
        assertEquals(1, out.size)
        assertEquals(10L, out[0].timestamp)
    }

    @Test fun normalMessageStartingLikeACallIsKept() {
        val out = NotificationTextParser.parse(raw(title = "Ana", messages = listOf(RawMessage("Ana", "Chamando você mais tarde", 1))))
        assertEquals(1, out.size)
    }
}
