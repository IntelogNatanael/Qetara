package com.example.wifidrop.pc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopWorkspaceFeedbackTest {
    @get:org.junit.Rule val language = desktopTestLanguage("es-PE")

    @Test
    fun collapsedDiscoveryKeepsASelectedDestinationBeyondTheFirstEight() {
        val peers = (1..10).map(::peer)
        val visible = desktopVisiblePeers(peers, peers.last().ip, expanded = false)
        assertEquals(8, visible.size)
        assertEquals(peers.take(7), visible.take(7))
        assertTrue(peers.last() in visible)
        assertEquals(peers, desktopVisiblePeers(peers, peers.last().ip, expanded = true))
    }

    @Test
    fun manualDestinationDoesNotFabricateADiscoveredPeer() {
        val peers = (1..10).map(::peer)
        assertEquals(peers.take(8), desktopVisiblePeers(peers, "192.0.2.200", expanded = false))
        assertEquals(peers.take(2), desktopVisiblePeers(peers.take(2), "", expanded = false))
    }

    @Test
    fun failedSendRetainsItsErrorAndExplainsTheCurrentRetryBlocker() {
        val error = "El equipo no responde."
        val issue = "Busca un equipo receptor o escribe su IP."
        assertEquals(
            DesktopSendFeedback(error, issue),
            desktopSendFeedback(DesktopTaskPhase.ERROR, error, listOf(issue))
        )
        assertNull(desktopSendFeedback(DesktopTaskPhase.ERROR, error, listOf(error)).nextIssue)
        assertNull(desktopSendFeedback(DesktopTaskPhase.ERROR, error, emptyList()).nextIssue)
    }

    @Test
    fun activeTransferShowsProgressUntilItHasStopped() {
        val issue = "Selecciona al menos un archivo."
        for (phase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)) {
            assertEquals(DesktopSendFeedback("En curso"), desktopSendFeedback(phase, "En curso", listOf(issue)))
        }
        assertEquals(DesktopSendFeedback(issue), desktopSendFeedback(DesktopTaskPhase.IDLE, "Listo", listOf(issue)))
    }

    @Test
    fun successfulBatchKeepsItsResultWhenTheSelectionBecomesEmpty() {
        val result = "Lote completado: 2 archivos verificados."
        val issue = "Selecciona al menos un archivo."
        assertEquals(DesktopSendFeedback(result, issue),
            desktopSendFeedback(DesktopTaskPhase.IDLE, result, listOf(issue), DesktopSendOutcome.COMPLETED))
    }

    @Test
    fun cancelledBatchKeepsItsResultAndExplainsAChangedRetryRequirement() {
        val result = "Lote cancelado después de 1 de 2 archivos. Los pendientes siguen seleccionados."
        val issue = "Uno de los archivos ya no existe."
        assertEquals(DesktopSendFeedback(result, issue),
            desktopSendFeedback(DesktopTaskPhase.IDLE, result, listOf(issue), DesktopSendOutcome.CANCELLED))
        assertEquals(DesktopSendFeedback(result),
            desktopSendFeedback(DesktopTaskPhase.IDLE, result, emptyList(), DesktopSendOutcome.CANCELLED))
    }

    @Test
    fun anotherSendShowsItsCurrentProgressEvenIfAnOldOutcomeWasPresent() {
        for (phase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)) {
            assertEquals(DesktopSendFeedback("Preparando otro archivo…"),
                desktopSendFeedback(phase, "Preparando otro archivo…", listOf("Selecciona al menos un archivo."), DesktopSendOutcome.COMPLETED))
        }
    }

    @Test
    fun fileSuccessPreservesTheDiscoveredIdentityAndChannelMembership() {
        val discovered = peer(1).copy(id = "stable-device-id", label = "Portátil", globalLanJoined = true,
            sessionActive = false, trustedByHost = false)
        val refreshed = desktopPeerAfterFileSent(listOf(discovered), discovered.ip, 1234L)
        assertEquals(discovered.copy(sessionActive = true, trustedByHost = true, lastSeenAtMs = 1234L), refreshed)
        assertEquals("Portátil (${discovered.ip})", desktopTransferDestination(listOf(discovered), discovered.ip))
    }

    @Test
    fun aManualDestinationDoesNotBorrowAnotherDevicesIdentity() {
        val host = "manual.local"
        assertEquals(DesktopLanPeer(host, host, host, true, true, false, 1234L),
            desktopPeerAfterFileSent(listOf(peer(1)), host, 1234L))
        assertEquals(host, desktopTransferDestination(listOf(peer(1)), host))
    }

    @Test
    fun preparationIdentifiesTheCurrentFileInsideABatch() {
        val destination = "Portátil (192.0.2.1)"
        assertEquals("Archivo 2 de 3 · Preparando grande.zip y conectando con $destination…",
            desktopFilePreparationStatus(java.io.File("grande.zip"), 1, 3, destination))
        assertEquals("Preparando grande.zip y conectando con $destination…",
            desktopFilePreparationStatus(java.io.File("grande.zip"), 0, 1, destination))
    }

    private fun peer(index: Int) = DesktopLanPeer(
        "peer-$index", "Equipo $index", "192.0.2.$index", true, true, false, 0L
    )
}
