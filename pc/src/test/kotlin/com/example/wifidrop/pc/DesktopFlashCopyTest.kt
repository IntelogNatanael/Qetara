package com.example.wifidrop.pc

import java.util.Locale
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DesktopFlashCopyTest {
    @Test
    fun contextualActionsNeverOfferAMessageForFilesOnlyOrAnEmptyDraft() {
        assertEquals(DesktopFlashSendActions.NONE, desktopFlashSendActions(" \n", 0))
        assertEquals(DesktopFlashSendActions.MESSAGE, desktopFlashSendActions("Hola 🙂", 0))
        assertEquals(DesktopFlashSendActions.FILES, desktopFlashSendActions(" \n", 3))
        assertEquals(DesktopFlashSendActions.BOTH, desktopFlashSendActions("Hola 🙂", 3))
    }

    @Test
    fun retainedCopyResolvesAtPresentationTimeAndUnknownLanguagesUseEnglish() {
        val retained = flashText("Archivo recibido: informe español.txt", "File received: informe español.txt")
        assertEquals("Archivo recibido: informe español.txt", retained.resolve(Locale.forLanguageTag("es-PE")))
        assertEquals("File received: informe español.txt", retained.resolve(Locale.US))
        assertEquals(retained.resolve(Locale.US), retained.resolve(Locale.JAPANESE))
    }

    @Test
    fun receiverGuidanceDoesNotAskTheRecipientToSendOrResend() {
        for (code in listOf("approval_expired", "connection_failed", "timeout")) {
            val receiver = flashFailureText(code, message = true, incoming = true)
            val sender = flashFailureText(code, message = true)
            assertNotEquals(sender.spanish, receiver.spanish)
            assertNotEquals(sender.english, receiver.english)
            assertFalse(receiver.english.contains("Send again"))
            assertFalse(receiver.spanish.contains("Vuelve a enviar"))
        }
    }

    @Test
    fun localDenialIsSeparateFromSilenceOrNoRouteAndMatchesOrdinaryTransfers() {
        val denied = flashFailureText("network_access_denied")
        val route = flashFailureText("network_unreachable")
        assertNotEquals(denied, route)
        assertNotEquals(denied, flashFailureText("discovery_failed"))
        assertEquals(denied.resolve(), actionableDesktopError(java.net.SocketException("Permission denied: getsockopt")))
        assertEquals(route.resolve(), actionableDesktopError(java.net.NoRouteToHostException()))
        assertEquals(denied, flashFailureText("network_access_denied", message = true))
    }

    @Test
    fun receiveHelpExcludesTunnelAndVirtualAddressesAndPrefersWireless() {
        val wired = "192.168.0.77"
        val wifi = "10.0.1.71"
        val labels = mapOf(wired to "Ethernet", wifi to "Wi-Fi", "10.2.0.2" to "VPN",
            "172.29.0.5" to "Virtual", "127.0.0.1" to "Wi-Fi", "bad" to "Wi-Fi")
        val addresses = labels.keys.toList() + listOf(wired, "192.168.4.4")
        assertEquals(listOf(wifi, wired), desktopFlashReceiveAddresses(addresses, labels))
        assertEquals(emptyList(), desktopFlashReceiveAddresses(addresses, emptyMap()))
    }

    @Test
    fun expandingAQueryDoesNotCountHiddenResultsAsMatches() {
        val label = flashScopeText(false, "plan", 7)
        assertEquals("Buscar en todos", label.spanish)
        assertEquals("Search all chats", label.english)
        assertEquals("Ver todos (+7)", flashScopeText(false, " ", 7).spanish)
        assertEquals("Receiver only", flashScopeText(true, "plan", 0).english)
    }

    @Test
    fun storageRecoveryRefersToTheActualIncomingContent() {
        val message = flashFailureText("storage_unavailable", message = true, incoming = true)
        val file = flashFailureText("storage_unavailable", message = false, incoming = true)
        assertTrue(message.spanish.contains("mensaje") && message.english.contains("message"))
        assertTrue(file.spanish.contains("permisos") && file.english.contains("permission"))
        for (copy in listOf(message, file)) {
            assertTrue(copy.spanish.contains("espacio") && copy.english.contains("space"))
            assertFalse(copy.spanish.contains("VPN") || copy.english.contains("VPN"))
        }
    }

    @Test
    fun allTransportFailuresHaveBothLanguagesWithoutUsingRemoteDiagnostics() {
        listOf("discovery_failed", "network_access_denied", "network_unreachable", "cancelled", "rejected", "expired", "approval_expired", "busy",
            "invalid_file", "invalid_batch", "batch_incompatible", "invalid_address", "peer_changed",
            "integrity_failed", "invalid_frame", "storage_unavailable", "incompatible", "connection_failed",
            "unconfirmed", "timeout", "unknown_code").forEach { code ->
            val text = flashFailureText(code)
            assertFalse(text.spanish.isBlank(), code)
            assertFalse(text.english.isBlank(), code)
            assertNotEquals(text.resolve(Locale.US), text.resolve(Locale.forLanguageTag("es")), code)
        }
        assertEquals("Text cannot exceed 16 KiB (16,384 bytes).", flashValidationText("text_too_large").resolve(Locale.US))
    }
}
