package com.example.wifidrop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChatTextLimitTest {
    @Test fun oversizedPasteNeverReplacesTheExistingSuffix() {
        val original = "Hola,\nfin del borrador 😃"
        var current = original
        var errors = 0
        applyChatEdit("Hola," + "a".repeat(1_999) + original.drop(5), { current = it }) { errors++ }
        assertEquals(original, current)
        assertEquals(1, errors)
        val exact = "x".repeat(1_998) + "😃"
        applyChatEdit(exact, { current = it }) { errors++ }
        assertEquals(exact, current)
        assertEquals(1, errors)
    }

    @Test fun previewsAndSearchKeepCompleteEmojiInsideTheLimit() {
        val message = "x".repeat(159) + "👋" + "rest"
        assertEquals("", message.limitedUtf16(0))
        assertEquals("x".repeat(159), message.limitedUtf16(160))
        assertEquals("x".repeat(159) + "👋", message.limitedUtf16(161))
        assertEquals("mañana", "mañana".limitedUtf16(160))
    }

    @Test fun restoredTextAndSendQueueDoNotSplitEmojiAtTheBoundary() {
        val before = "ñ".repeat(1_999)
        assertEquals(before, (before + "🚀").limitedChatText())
        assertFalse((before + "🚀").limitedChatText().last().isHighSurrogate())
        val exact = before.drop(1) + "🚀"
        assertEquals(exact, (exact + "after").limitedChatText())
    }
}
