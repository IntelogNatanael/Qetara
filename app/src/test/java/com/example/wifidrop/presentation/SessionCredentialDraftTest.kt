package com.example.wifidrop.presentation

import com.example.wifidrop.*
import org.junit.Assert.*
import org.junit.Test

class SessionCredentialDraftTest : LocalizedResourcesTest() {
    private val target = P2pResolvedTarget("pc-A", "192.168.1.8", "PC", ConnectionMode.LAN)
    private val network = "lan:true:192.168.1.7"
    private val active = P2pSessionState(
        "ABCD1234", "123456", 10_000L, localDeviceIdShort = "self",
        connectionNetworkKey = network, connectionTargetIp = target.ip, connectionTargetPeerId = target.peerId,
        lastAutoSyncedPeerIp = target.ip,
        confirmation = P2pSessionConfirmation(target.ip, target.peerId, network, "ABCD1234", "123456", 100L)
    )
    private val edited = SessionCredentialDraft("EFGH5678", "654321")
    private fun apply(state: P2pSessionState, busy: Boolean = false) =
        state.applyCredentialDraft(target, network, busy, 1000L, 120L, "ok")

    @Test fun networkAvailabilityDoesNotAnnounceSessionSuccessOrRepeatFeedback() {
        val effects = P2pUiEffectsPresenter()
        assertNull(effects.onSessionReadyChanged(false))
        val first = checkNotNull(effects.onSessionReadyChanged(true))
        assertTrue(first.triggerSuccessHaptic)
        assertNull(first.feedback)
        assertNull(effects.onSessionReadyChanged(true))
        assertNull(effects.onSessionReadyChanged(false))
        assertTrue(checkNotNull(effects.onSessionReadyChanged(true)).triggerSuccessHaptic)
    }

    @Test fun incompleteEditNeverChangesTheLiveReceiverOrItsConfirmation() {
        val partial = active.editCredentials { it.copy(pin = "619") }
        assertEquals(active.token, partial.token)
        assertEquals(active.pin, partial.pin)
        assertEquals(active.confirmation, partial.confirmation)
        assertEquals("619", partial.editorValues.pin)
        assertNull(apply(partial))
        assertEquals(active, partial.editCredentials { it.copy(pin = active.pin) })
    }

    @Test fun manualFallbackStartsBlankAndRejectsPartialOrLocalDefaults() {
        val pc = active.copy(syncStatus = "emparejamiento_manual_requerido", confirmation = null)
        assertEquals(SessionCredentialDraft("", ""), pc.editorValues)
        assertNull(apply(pc))
        val missingPin = pc.editCredentials { it.copy(token = edited.token) }
        assertNull(apply(missingPin))
        assertEquals("", missingPin.editorValues.pin)
        val confirmed = checkNotNull(apply(missingPin.editCredentials { it.copy(pin = edited.pin) }))
        assertNull(confirmed.credentialDraft)
        assertEquals(edited, confirmed.editorValues)
        assertEquals(edited.token, confirmed.confirmation?.token)
        assertEquals(edited.pin, confirmed.confirmation?.pin)
        assertEquals("pc-A", confirmed.confirmation?.peerId)
        assertEquals(120L, confirmed.confirmation?.confirmedAtElapsedMs)
    }

    @Test fun renewalPreservesIncompleteInputWithoutConfirmingItOrRevealingLocalCodes() {
        val local = active.copy(syncStatus = "emparejamiento_manual_requerido")
        val pending = local.editCredentials { it.copy(token = edited.token) }
        val renewed = pending.renewLocalSession(30, 12_000L)
        assertEquals(1_812_000L, renewed.expiresAtMs)
        assertEquals(pending.credentialDraft, renewed.credentialDraft)
        assertEquals(active.token, renewed.token)
        assertEquals(active.pin, renewed.pin)
        assertNull(renewed.confirmation)
        assertNull(renewed.lastAutoSyncedPeerIp)
        assertEquals(SessionCredentialDraft("", ""), renewed.copy(credentialDraft = null).editorValues)
        assertNull(observeSessionConnectionContext(renewed, "other", target, null, 13_000L).credentialDraft)
        val syncing = active.copy(syncing = true)
        assertEquals(syncing, syncing.renewLocalSession(30, 12_000L))
    }

    @Test fun refuseStaleEditsForAnotherEndpointNetworkOrExpiredSession() {
        val draft = active.editCredentials { edited }
        assertNull(apply(draft.copy(connectionTargetIp = "192.168.1.10")))
        assertNull(apply(draft.copy(connectionTargetPeerId = "other")))
        assertNull(apply(draft.copy(connectionNetworkKey = "other")))
        assertNull(apply(draft.copy(expiresAtMs = 1000L)))
        assertNull(apply(draft.copy(syncing = true)))
        assertNull(apply(draft, busy = true))
        assertNull(observeSessionConnectionContext(draft, network, target.copy(peerId = "other"), null, 150L).credentialDraft)
    }

    @Test fun saveLocalPairWithoutClaimingAnExchangeWithAPeer() {
        val local = observeSessionConnectionContext(active, network, null, null, 120L)
        val result = local.editCredentials { edited }.applyCredentialDraft(null, network, false, 200L, 130L, "ok")
        assertEquals(edited, result?.editorValues)
        assertNull(result?.confirmation)
        assertNull(result?.credentialDraft)
    }

    @Test fun runningAndQueuedTransfersBlockChangesButListeningAndTerminalEntriesDoNot() {
        val listener = TransferRuntimeState(receiverListening = true)
        assertFalse(listener.hasTransferInProgress)
        assertTrue(listener.copy(receiving = true).hasTransferInProgress)
        assertTrue(listener.copy(sending = true).hasTransferInProgress)
        for (status in SendQueueStatus.entries) {
            val item = SendQueueItemSnapshot("file", "qa", target.ip, null, status, 0L, 0L, 0, 1, null, 0L)
            val expected = status !in setOf(SendQueueStatus.SUCCESS, SendQueueStatus.CANCELED, SendQueueStatus.FAILED)
            assertEquals(status.name, expected, listener.copy(sendQueue = listOf(item)).hasTransferInProgress)
        }
    }

    @Test fun ownManualAddressAndWifiDirectErrorsAreRecognized() {
        assertTrue(isOwnConnectionAddress("192.168.1.007", "192.168.1.7"))
        assertFalse(isOwnConnectionAddress("192.168.1.8", "192.168.1.7"))
        assertFalse(isOwnConnectionAddress("not an IP", null))
        for (id in listOf(R.string.rt_wifi_join_failed, R.string.rt_wifi_search_failed, R.string.rt_wifi_create_failed)) {
            assertTrue(isDirectActionFailure(appString(id, appString(R.string.rt_wifi_busy))))
        }
        assertFalse(isDirectActionFailure(appString(R.string.rt_wifi_searching)))
    }
}
