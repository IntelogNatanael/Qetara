package com.example.wifidrop.presentation

import com.example.wifidrop.localizeRuntimeStatus

data class P2pTransientUiEffect(
    val feedback: P2pFeedbackMessage? = null,
    val triggerSuccessHaptic: Boolean = false
)

class P2pUiEffectsPresenter {
    private var wasReady: Boolean = false
    private var lastTokenSyncFeedback: String = ""
    private var lastShareFeedback: String = ""
    private var lastMessageFeedback: String = ""

    // LAN availability alone is not a peer connection. The session already has its own
    // localized status, so do not add a second success message at every Wi-Fi change.
    fun onSessionReadyChanged(ready: Boolean): P2pTransientUiEffect? {
        val becameReady = ready && !wasReady
        wasReady = ready
        return if (becameReady) P2pTransientUiEffect(triggerSuccessHaptic = true) else null
    }

    fun relaySyncStatus(rawMessage: String): P2pFeedbackMessage? {
        val message = relayableFeedbackMessage(
            rawMessage = rawMessage,
            lastFeedback = lastTokenSyncFeedback,
            suppressProgressMessages = true
        ) ?: return null
        lastTokenSyncFeedback = message
        return P2pFeedbackMessage(
            message = localizePresentationStatus(message),
            isError = isLikelyErrorMessage(message)
        )
    }

    fun relayShareStatus(rawMessage: String): P2pFeedbackMessage? {
        val message = relayableFeedbackMessage(
            rawMessage = rawMessage,
            lastFeedback = lastShareFeedback
        ) ?: return null
        lastShareFeedback = message
        return P2pFeedbackMessage(
            message = localizePresentationStatus(message),
            isError = isIncompleteAttachmentRecovery(message) || isLikelyErrorMessage(message)
        )
    }

    fun relayMessageStatus(rawMessage: String): P2pFeedbackMessage? {
        val message = relayableFeedbackMessage(
            rawMessage = rawMessage,
            lastFeedback = lastMessageFeedback
        ) ?: return null
        if (isMessageStatusSending(message)) return null
        lastMessageFeedback = message
        return P2pFeedbackMessage(
            message = localizeRuntimeStatus(message),
            isError = isLikelyErrorMessage(message)
        )
    }
}
