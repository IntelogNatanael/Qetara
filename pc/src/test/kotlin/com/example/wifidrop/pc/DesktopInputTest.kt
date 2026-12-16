package com.example.wifidrop.pc

import org.junit.Test
import kotlin.test.*

class DesktopInputTest {
    @get:org.junit.Rule val language = desktopTestLanguage("es-PE")

    @Test fun selectionRequiresReselectingAfterAnAddressChangesOrGetsReused() {
        val peer = DesktopLanPeer("ana", "Móvil", "10.1.2.3", true, true, false, 25)
        assertNull(desktopDestinationIssue(peer.ip, peer, listOf(peer.copy(label = "Otro nombre"))))
        assertNotNull(desktopDestinationIssue(peer.ip, peer, listOf(peer.copy(id = "otro"))))
        assertNotNull(desktopDestinationIssue(peer.ip, peer, listOf(peer.copy(ip = "10.1.2.4"))))
        assertNotNull(desktopDestinationIssue(peer.ip, peer, listOf(peer.copy(sessionActive = false))))
        assertNotNull(desktopDestinationIssue(peer.ip, peer, emptyList()))
        assertNull(desktopDestinationIssue(peer.ip, null, emptyList()))
    }

    @Test fun addingATunnelDoesNotRevokePhysicalLanButChangingSubnetsDoes() {
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.0.1", 0)
        val vpn = LocalNetworkEndpoint("VPN", "10.0.0.1", 2)
        assertFalse(desktopLocalNetworkChanged(emptyList(), listOf(wifi)))
        assertFalse(desktopLocalNetworkChanged(listOf(wifi), listOf(vpn, wifi)))
        assertTrue(desktopLocalNetworkChanged(listOf(wifi), listOf(vpn)))
        assertTrue(desktopLocalNetworkChanged(listOf(wifi), listOf(wifi.copy(address = "192.168.2.3"))))
    }

    @Test fun invalidSettingsAreNotShortenedIntoAValidValue() {
        assertEquals(65535, desktopNumber(" 65535 ", 1..65535))
        assertEquals(1440, desktopNumber("1440", 1..1440))
        for (value in listOf("65536", "655351", "9,99", "9e3", "8-91", "+15", "-1", "０９", "0", "")) {
            assertNull(desktopNumber(value, 1..65535), value)
        }
        assertNull(desktopNumber("100", 1..10))
        assertNull(desktopNumber("14405", 1..1440))
    }

    @Test fun sessionInputPreservesExtraAndUnexpectedCharactersForCorrection() {
        assertEquals("ABC123", desktopTokenInput(" aBC123 "))
        assertTrue(desktopValidPin("000042"))
        assertTrue(desktopValidToken("ABC123"))
        assertFalse(desktopValidToken(desktopTokenInput("a".repeat(33))))
        assertFalse(desktopValidToken(desktopTokenInput("abß234")))
        assertFalse(desktopValidPin("0000001"))
        assertFalse(desktopValidPin("012x345"))
    }

    @Test fun chatAcceptsOneReadableFileAndDoesNotReplaceADifferentAttachment() {
        val file = java.io.File.createTempFile("qetara-drop", ".txt")
        try {
            assertNull(desktopChatDropIssue(listOf(file), ""))
            assertNull(desktopChatDropIssue(listOf(file), file.absolutePath))
            assertNotNull(desktopChatDropIssue(listOf(file), "other.txt"))
            assertNotNull(desktopChatDropIssue(listOf(file, file), ""))
            assertNotNull(desktopChatDropIssue(listOf(file.parentFile), ""))
        } finally {
            file.delete()
        }
    }

    @Test fun chatSearchHandlesDuplicatesAndAccentsWithinTheSelectedThread() {
        val entry = DesktopChatEntry("01:20", DesktopChatScope.DIRECT, DesktopChatDirection.INCOMING, "Móvil", "10.0.0.2", "Reunión")
        val duplicate = entry.copy()
        assertNotEquals(entry.rowKey, duplicate.rowKey)
        val both = listOf(entry, duplicate)
        for (text in listOf("reunion", "MOVIL", "10.0.0.2")) assertEquals(both, desktopChatSearch(both, text))
        assertTrue(desktopChatSearch(both, "ausente").isEmpty())
    }

    @Test fun messageFitsTheProtocolLimitOrStaysIntactForEditing() {
        val exact = "a".repeat(1_998) + "🙂"
        assertNull(desktopMessageIssue("  $exact  "))
        val overflow = "a".repeat(1_999) + "🙂"
        assertTrue(desktopMessageIssue(overflow)!!.contains("1 carácter"))
        assertTrue(desktopMessageIssue(overflow + "b")!!.contains("2 caracteres"))
        assertEquals(2001, overflow.length)
        assertTrue(overflow.endsWith("🙂"))
    }

    @Test fun missingOrPendingAttachmentBlocksEvenAnOtherwiseValidText() {
        val path = java.io.File("absent")
        val pending = DesktopFilesInspection(listOf(path))
        val missing = DesktopFilesInspection(listOf(path), listOf(DesktopSelectedFileInfo(path, problem = DesktopSelectedFileProblem.MISSING)))
        fun blocker(files: DesktopFilesInspection, text: String = "listo", joined: Boolean = true, receive: Boolean = true) =
            desktopMessageBlocker(text, files, true, DesktopChatScope.GLOBAL_LAN, null, true, receive, joined)
        val none = DesktopFilesInspection(emptyList())
        assertNull(blocker(none, receive = false))
        assertNotNull(blocker(none, joined = false))
        assertEquals(pending.sendIssue, blocker(pending))
        assertEquals(missing.sendIssue, blocker(missing))
        assertNotNull(blocker(none, "t".repeat(2001)))
        assertNotNull(blocker(DesktopFilesInspection(listOf(path), listOf(DesktopSelectedFileInfo(path, 4))), receive = false))
    }
}
