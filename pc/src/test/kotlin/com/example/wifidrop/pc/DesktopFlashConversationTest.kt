package com.example.wifidrop.pc

import com.example.wifidrop.protocol.flash.FlashPeer
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopFlashConversationTest {
    private val ana = FlashPeer("ana", "Móvil", "192.168.1.2", 8989, 1_000)
    private fun item(peer: FlashPeer, id: String) = DesktopFlashTransfer(
        id, "planificación.pdf", peer.label, 9L, false, peer = peer, phase = DesktopFlashPhase.COMPLETE
    )

    @Test
    fun compactPreviewRespectsTheCurrentActivationAndKeepsAmbiguousResultsInspectable() {
        val first = item(ana, "first").copy(textBody = "Original")
        val foreign = item(ana.copy(id = "another"), "second").copy(textBody = "Other device")
        val incoming = item(ana, "third").copy(phase = DesktopFlashPhase.TRANSFERRING)
        val recent = listOf(incoming, foreign, first)
        assertEquals(FlashChatPreview(1, first, 1), flashChatPreview(recent, ana))
        assertEquals(FlashChatPreview(0, null, 2), flashChatPreview(recent, ana.copy(port = 9999)))
        assertEquals(FlashChatPreview(2, foreign, 0), flashChatPreview(recent, null))
        assertNull(flashChatPreview(recent, ana).detail)
        val unconfirmed = first.copy(outgoing = true, phase = DesktopFlashPhase.UNCONFIRMED)
        assertEquals(unconfirmed, flashChatPreview(listOf(foreign, unconfirmed), ana).detail)
        val saved = first.copy(receiptUnconfirmed = true)
        assertEquals(saved, flashChatPreview(listOf(saved), ana).detail)
        assertNull(flashChatPreview(listOf(first, unconfirmed), ana).detail)
    }

    @Test
    fun searchCoversFullMessageNameEndpointAndFileWithoutMergingDevices() {
        val one = item(ana, "1").copy(textBody = "Entre líneas\nÚltimo párrafo 🙂")
        val two = item(ana.copy(id = "otro"), "2")
        val three = item(ana.copy(port = 9867), "3")
        val entries = listOf(one, two, three)
        assertEquals(listOf(one), flashConversation(entries, ana.copy(label = "Renombrado"), " ultimo PARRAFO "))
        assertEquals(listOf(two, three), flashConversation(entries, null, "PLANIFICACION"))
        assertEquals(entries, flashConversation(entries, null, "movil"))
        assertEquals(listOf(three), flashConversation(entries, null, "192.168.1.2:9867"))
        assertTrue(flashConversation(entries, ana.copy(address = "192.168.1.3"), "").isEmpty())
        assertEquals(ana, listOf(ana).liveMatch(ana.copy(expiresAtMs = 0), 998))
        assertNull(listOf(ana).liveMatch(ana, 1_000))
    }

    @Test
    fun largeBatchesDoNotEvictCancelActionOrExposePendingMessages() {
        val active = item(ana, "active").copy(phase = DesktopFlashPhase.WAITING)
        val entries = (1..128).map { item(ana, it.toString()) }
        val kept = recentFlashTransfers(listOf(active) + entries)
        assertEquals(active, kept.first())
        assertEquals(entries.takeLast(DESKTOP_FLASH_RECENT_LIMIT), flashConversation(kept, null, ""))
    }

    @Test
    fun rejectsSelfMalformedPublicOrTruncatedInputAndKeepsFullPort() {
        val own = listOf("10.0.0.4")
        listOf("127.0.0.1", "010.000.0.4", "10,0,0,4", "192.168.192.1990", "192.168.1.8:8989",
            "172.32.0.1", "8.8.8.8", "100.64.1.2", "192.168.1.256", "192.168.x.3").forEach {
            assertNull(desktopFlashManualTarget(it, "8989", own), it)
        }
        listOf("100000", "65536", "0", "1a2", "-80", "1.2", "  ").forEach {
            assertNull(desktopFlashManualTarget("172.30.1.2", it, own), it)
        }
        assertEquals(FlashManualTarget("172.30.1.2", 65535), desktopFlashManualTarget(" 172,030,1,2 ", "65535", own))
        assertEquals(FlashManualTarget("169.254.12.2", 1), desktopFlashManualTarget("169.254.12.2", "1", own))
    }
}
