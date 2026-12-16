package com.example.wifidrop.presentation

import com.example.wifidrop.ChatMessageScope
import com.example.wifidrop.P2pMainTab
import com.example.wifidrop.R
import com.example.wifidrop.appString
import com.example.wifidrop.localizeRuntimeStatus

data class P2pTransientUiEffect(
    val feedback: P2pFeedbackMessage? = null,
    val triggerSuccessHaptic: Boolean = false
)

class P2pUiEffectsPresenter {
    private var visibleTab: P2pMainTab? = null

    internal fun onTabVisible(tab: P2pMainTab) {
        visibleTab = tab
    }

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
        if (rawMessage.isBlank() || isSessionSyncProgress(rawMessage)) {
            lastTokenSyncFeedback = ""
            return null
        }
        val message = relayableFeedbackMessage(rawMessage, lastTokenSyncFeedback) ?: return null
        lastTokenSyncFeedback = message
        val instruction = when {
            isSessionSyncManualPairingRequired(message) -> R.string.pr_error_manual_pairing
            isSessionSyncApprovalRequired(message) -> R.string.pr_error_approval_required
            else -> null
        }
        // Connect already shows the editor or approval instructions and the ready actions.
        if (visibleTab == P2pMainTab.CONNECTION && (instruction != null || isSessionSyncConfirmed(message))) return null
        if (instruction != null) return P2pFeedbackMessage(appString(instruction))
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

    fun relayMessageStatus(rawMessage: String, scope: ChatMessageScope? = null): P2pFeedbackMessage? {
        if (rawMessage.isBlank() || isMessageStatusSending(rawMessage)) {
            lastMessageFeedback = ""
            return null
        }
        val message = relayableFeedbackMessage(rawMessage, lastMessageFeedback) ?: return null
        lastMessageFeedback = message
        val visibleConversation = when (scope) {
            ChatMessageScope.DIRECT -> visibleTab == P2pMainTab.MESSAGES
            ChatMessageScope.GLOBAL_LAN -> visibleTab == P2pMainTab.CHANNEL
            else -> false
        }
        if (visibleConversation && isMessageTimelineStatus(message)) return null
        return P2pFeedbackMessage(
            message = localizeRuntimeStatus(message),
            isError = isLikelyErrorMessage(message)
        )
    }
}
