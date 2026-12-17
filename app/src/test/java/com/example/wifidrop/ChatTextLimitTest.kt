package com.example.wifidrop

import com.example.wifidrop.protocol.limitedUtf16

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ChatTextLimitTest {
    @Test fun anUnnamedRecipientStillFallsBackToTheirAddressAfterSaving() {
        assertEquals(null, optionalPeerLabel(null))
        assertEquals(null, optionalPeerLabel(" \t "))
        assertEquals("Sala 1", optionalPeerLabel(" Sala   1 "))
        assertEquals("peer", optionalPeerLabel("peer"))
    }

    @Test fun senderAndRosterLabelsUseTheSameLimitWithoutDamagingTheMessage() {
        val prefix = "A".repeat(63)
        val label = prefix + "🙂"
        val payload = ChatMessageScopeCodec.encodeUserPayload("Hola 🙂", ChatMessageScope.GLOBAL_LAN, senderLabel = label)
        val message = ChatMessageScopeCodec.decodeFromTransport(payload) as ChatMessageScopeCodec.DecodedChatPayload.User
        assertEquals("Hola 🙂", message.text)
        assertEquals(prefix, message.senderLabel)
        val peer = ChatTransportPeer("test", label, "192.0.2.20")
        val encoded = ChatMessageScopeCodec.encodeDirectRoster(listOf(peer))
        val roster = ChatMessageScopeCodec.decodeFromTransport(encoded) as ChatMessageScopeCodec.DecodedChatPayload.DirectRoster
        assertEquals(peer.copy(label = prefix), roster.peers.single())
    }

    @Test fun aStoredNicknameCannotEndInHalfAnEmoji() {
        val prefix = "n".repeat(47)
        val exact = "n".repeat(46) + "🙂"
        assertEquals(prefix, normalizePeerAlias(prefix + "🙂"))
        assertEquals(prefix, normalizePeerAlias(prefix + '\uD83D'))
        assertEquals(exact, normalizePeerAlias(exact))
        assertEquals(exact, normalizePeerAlias(exact + "…"))
    }

    @Test fun nicknameNormalizationIsStableAndAllowsRemoval() {
        val long = "n".repeat(46) + "  🙂"
        assertEquals("n".repeat(46), normalizePeerAlias(long))
        assertEquals("Sala de lectura", normalizePeerAlias("  Sala   de\tlectura  "))
        assertEquals("", normalizePeerAlias(" \t "))
        assertEquals(normalizePeerAlias(long), normalizePeerAlias(normalizePeerAlias(long)))
    }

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
