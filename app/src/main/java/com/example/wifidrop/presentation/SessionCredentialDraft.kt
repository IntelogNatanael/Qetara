package com.example.wifidrop.presentation

import com.example.wifidrop.FileTransfer
import com.example.wifidrop.SendQueueStatus
import com.example.wifidrop.TransferRuntimeState
import com.example.wifidrop.TransferSecurity

/** In memory only. Partial edits never become the credentials of the running receiver. */
data class SessionCredentialDraft(val token: String, val pin: String) {
    val complete: Boolean get() = FileTransfer.isValidToken(token) && TransferSecurity.isValidPin(pin)

    override fun toString(): String = "SessionCredentialDraft(redacted)"
}

internal val TransferRuntimeState.hasTransferInProgress: Boolean
    get() = receiving || sending || sendActiveCount > 0 || sendQueue.any {
        when (it.status) {
            SendQueueStatus.QUEUED, SendQueueStatus.RUNNING, SendQueueStatus.RETRY_WAIT, SendQueueStatus.PAUSED -> true
            else -> false
        }
    }

internal val P2pSessionState.editorValues: SessionCredentialDraft
    get() = credentialDraft ?: if (isSessionSyncManualPairingRequired(syncStatus)) {
        // Never offer our own pre-filled credentials as those of a newly selected PC.
        SessionCredentialDraft("", "")
    } else SessionCredentialDraft(token, pin)

internal fun P2pSessionState.editCredentials(
    transform: (SessionCredentialDraft) -> SessionCredentialDraft
): P2pSessionState {
    if (syncing) return this
    val draft = transform(editorValues)
    return copy(credentialDraft = draft.takeUnless { it == copy(credentialDraft = null).editorValues })
}

/** Renewal extends the local session, not the confirmation of a remote peer. A pending
 * edit is still scoped to its original endpoint by observeSessionConnectionContext. */
internal fun P2pSessionState.renewLocalSession(minutes: Int, nowMs: Long): P2pSessionState {
    if (syncing) return this
    return copy(
        expiresAtMs = computeRenewedSessionExpiry(nowMs, minutes),
        syncStatus = if (isSessionSyncManualPairingRequired(syncStatus)) syncStatus else buildSessionRenewedStatus(minutes),
        confirmation = null,
        lastAutoSyncedPeerIp = null,
        readinessChangedAtMs = nowMs
    )
}

/** Validate and commit the pair in one emission. No intermediate invalid session can reach the service. */
internal fun P2pSessionState.applyCredentialDraft(
    target: P2pResolvedTarget?,
    networkKey: String,
    transferBusy: Boolean,
    nowMs: Long,
    elapsedMs: Long,
    status: String
): P2pSessionState? {
    val proposed = editorValues
    if (transferBusy || syncing || expiresAtMs <= nowMs || !proposed.complete) return null
    if (connectionNetworkKey != networkKey || target?.ip != connectionTargetIp ||
        target?.peerId != connectionTargetPeerId || (target == null && credentialDraft == null)) return null
    return copy(
        token = proposed.token,
        pin = proposed.pin,
        credentialDraft = null,
        confirmation = target?.let {
            P2pSessionConfirmation(it.ip, it.peerId, networkKey, proposed.token, proposed.pin, elapsedMs)
        },
        lastAutoSyncedPeerIp = target?.ip,
        readinessChangedAtMs = nowMs,
        syncStatus = status
    )
}
