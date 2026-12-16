package com.example.wifidrop

import com.example.wifidrop.presentation.*
import org.junit.Assert.*
import org.junit.Test

class PreparedContentPolicyTest {
    private val a = P2pResolvedTarget("one", "192.168.1.2", "Laptop", ConnectionMode.LAN)
    private val b = P2pResolvedTarget("two", "192.168.1.3", "Laptop", ConnectionMode.LAN)

    @Test fun distinguishSameNameNewDeviceNewAddressAndTransport() {
        assertTrue(needsDraftRecipientReview(listOf(a), listOf(b)))
        assertTrue(needsDraftRecipientReview(listOf(a), listOf(a.copy(peerId = "other"))))
        assertTrue(needsDraftRecipientReview(listOf(a), listOf(a.copy(ip = b.ip))))
        assertTrue(needsDraftRecipientReview(listOf(a), listOf(a.copy(mode = ConnectionMode.WIFI_DIRECT))))
        assertTrue(needsDraftRecipientReview(listOf(a), listOf(a, b)))
    }

    @Test fun initialSelectionRenameAndReorderingDoNotInterrupt() {
        assertFalse(needsDraftRecipientReview(emptyList(), listOf(a)))
        assertFalse(needsDraftRecipientReview(listOf(a), emptyList()))
        assertFalse(needsDraftRecipientReview(listOf(a, b), listOf(b, a.copy(label = "Office"))))
    }

    private data class Document(val uri: String, val name: String = "notas.txt")
    @Test fun removeExactlyOneOfTwoEqualNamesAndPreserveOtherComposers() {
        val first = Document("a")
        val second = Document("b")
        val both = P2pAttachmentDraft(listOf(first, second))
        val original = P2pAttachmentDrafts<Document>()
            .update(P2pAttachmentContext.DIRECT_CHAT) { both }
            .update(P2pAttachmentContext.FILES) { both }
        val next = original.update(P2pAttachmentContext.DIRECT_CHAT) { it.without(second, Int::toString) }
        val chat = next.draft(P2pAttachmentContext.DIRECT_CHAT)
        assertEquals(listOf(first), chat.files)
        assertEquals("1", chat.status)
        assertSame(chat, chat.without(second, Int::toString))
        assertEquals(both, next.draft(P2pAttachmentContext.FILES))
        assertEquals(P2pAttachmentDraft<Document>(), chat.without(first, Int::toString))
    }

    @Test fun delayedAdditionMergesIntoRemainingSelection() {
        val retained = Document("a")
        val removed = Document("b")
        val next = Document("c")
        val draft = P2pAttachmentDraft(listOf(retained, removed)).without(removed, Int::toString)
        assertEquals(listOf(retained, next), mergeAttachmentFiles(draft.files, listOf(next), Document::uri))
    }
}
