package com.example.wifidrop.presentation

import com.example.wifidrop.R
import com.example.wifidrop.appString

import com.example.wifidrop.ChatChannel
import com.example.wifidrop.ChatMessageScope
import com.example.wifidrop.ChatMessageScopeCodec
import com.example.wifidrop.ConnectionMode
import com.example.wifidrop.KnownPeerSnapshot
import com.example.wifidrop.backend.P2pBackend

data class P2pOutboundOrchestrationInput(
    val outboundContext: P2pOutboundContext,
    val sessionToken: String,
    val sessionPin: String,
    val deviceLabel: String,
    val chatDraft: String,
    val selectedFiles: List<P2pOutboundSelection>,
    val resolvedTargetIp: String?,
    val chatDirectTargetIp: String?,
    val chatDirectTargetIps: List<String>,
    val chatDirectTargets: List<P2pResolvedTarget>,
    val activeConnectionMode: ConnectionMode,
    val chatChannel: ChatChannel,
    val globalLanJoined: Boolean,
    val lastSendTargetIp: String?,
    val globalChatTargets: List<KnownPeerSnapshot>,
    val directChannelTargets: List<KnownPeerSnapshot>
)

data class P2pOutboundOrchestrationResult(
    val feedback: P2pFeedbackMessage? = null,
    val clearChatDraft: Boolean = false
)

class P2pOutboundPresenter(
    private val backend: P2pBackend,
    private val shareImportPresenter: P2pShareImportPresenter,
    private val localDeviceId: String
) {
    fun sendSelectedFiles(
        input: P2pOutboundOrchestrationInput,
        targetIpOverride: String? = null,
        announce: Boolean = true,
        clearSelectionAfterSend: Boolean = false
    ): P2pOutboundOrchestrationResult {
        val selectionInput = input.copy(selectedFiles = shareImportPresenter.selectedFiles(P2pAttachmentContext.FILES))
        val decision = buildFileBatchSendPlan(
            context = selectionInput.outboundContext,
            targetIp = targetIpOverride?.trim().takeUnless { it.isNullOrBlank() }
                ?: selectionInput.resolvedTargetIp,
            fileCount = selectionInput.selectedFiles.size
        )
        val plan = when (decision) {
            is P2pOutboundDecision.Blocked -> {
                return P2pOutboundOrchestrationResult(
                    feedback = P2pFeedbackMessage(decision.message, isError = true)
                )
            }
            is P2pOutboundDecision.Ready -> decision.plan
        }

        queueSelectedFiles(selectionInput, plan.targetIp)
        shareImportPresenter.markFilesQueued(
            status = plan.shareImportStatus,
            clearSelectionAfterSend = clearSelectionAfterSend
        )
        return P2pOutboundOrchestrationResult(
            feedback = plan.feedbackMessage
                .takeIf { announce }
                ?.let(::P2pFeedbackMessage)
        )
    }

    fun sendToLastTarget(input: P2pOutboundOrchestrationInput): P2pOutboundOrchestrationResult {
        val lastIp = input.lastSendTargetIp?.trim().takeUnless { it.isNullOrBlank() }
        if (lastIp == null) {
            shareImportPresenter.updateStatus(appString(R.string.pr_last_target_missing))
            return P2pOutboundOrchestrationResult()
        }
        return sendSelectedFiles(
            input = input,
            targetIpOverride = lastIp
        )
    }

    fun sendGlobalMessage(input: P2pOutboundOrchestrationInput): P2pOutboundOrchestrationResult {
        val selectionInput = input.copy(selectedFiles = shareImportPresenter.selectedFiles(P2pAttachmentContext.CHANNEL))
        val decision = buildGlobalMessageSendPlan(
            context = selectionInput.outboundContext,
            draft = selectionInput.chatDraft,
            selectedFilesCount = selectionInput.selectedFiles.size,
            globalLanJoined = selectionInput.globalLanJoined,
            targetCount = selectionInput.globalChatTargets.size
        )
        val plan = when (decision) {
            is P2pOutboundDecision.Blocked -> {
                return P2pOutboundOrchestrationResult(
                    feedback = P2pFeedbackMessage(decision.message, isError = true)
                )
            }
            is P2pOutboundDecision.Ready -> decision.plan
        }

        plan.message?.let { message ->
            backend.sendBroadcastMessage(
                token = selectionInput.sessionToken,
                pin = selectionInput.sessionPin,
                deviceLabel = selectionInput.deviceLabel,
                message = message,
                scope = ChatMessageScope.GLOBAL_LAN,
                channelLabel = appString(R.string.pr_wifi_channel),
                targetPeerIds = selectionInput.globalChatTargets.map { it.id },
                targetIps = selectionInput.globalChatTargets.map { it.ip },
                targetLabels = selectionInput.globalChatTargets.map { it.label.ifBlank { it.ip } }
            )
        }
        if (plan.includeFiles) {
            selectionInput.selectedFiles.forEach { item ->
                val offer = backend.registerChannelFileOffer(
                    fileUri = item.uri,
                    fileName = item.name,
                    deviceLabel = selectionInput.deviceLabel
                )
                backend.sendBroadcastMessage(
                    token = selectionInput.sessionToken,
                    pin = selectionInput.sessionPin,
                    deviceLabel = selectionInput.deviceLabel,
                    message = ChatMessageScopeCodec.encodeChannelFileOffer(offer),
                    scope = ChatMessageScope.GLOBAL_LAN,
                    channelLabel = appString(R.string.pr_wifi_channel),
                    targetPeerIds = selectionInput.globalChatTargets.map { it.id },
                    targetIps = selectionInput.globalChatTargets.map { it.ip },
                    targetLabels = selectionInput.globalChatTargets.map { it.label.ifBlank { it.ip } }
                )
            }
            shareImportPresenter.markChannelComposerFilesQueued(
                selectionInput.selectedFiles.size
            )
        }
        return P2pOutboundOrchestrationResult(
            feedback = P2pFeedbackMessage(plan.feedbackMessage),
            clearChatDraft = plan.message != null
        )
    }

    fun sendChatComposerPayload(
        input: P2pOutboundOrchestrationInput,
        channel: ChatChannel
    ): P2pOutboundOrchestrationResult {
        return when (channel) {
            ChatChannel.GLOBAL -> sendGlobalMessage(input)

            ChatChannel.DIRECT -> sendDirectChatPayload(input)
        }
    }

    fun retryMessage(messageId: String, deviceLabel: String): P2pFeedbackMessage {
        backend.retryMessage(messageId, deviceLabel)
        return P2pFeedbackMessage(appString(R.string.pr_retry_scheduled))
    }

    fun cancelQueuedMessage(messageId: String): P2pFeedbackMessage {
        backend.cancelPendingMessage(messageId)
        return P2pFeedbackMessage(appString(R.string.pr_message_cancel_requested))
    }

    private fun sendDirectChatPayload(
        input: P2pOutboundOrchestrationInput
    ): P2pOutboundOrchestrationResult {
        val selectionInput = input.copy(selectedFiles = shareImportPresenter.selectedFiles(P2pAttachmentContext.DIRECT_CHAT))
        val decision = buildDirectChatComposerPlan(
            context = selectionInput.outboundContext,
            draft = selectionInput.chatDraft,
            selectedFilesCount = selectionInput.selectedFiles.size,
            targetIps = selectionInput.chatDirectTargetIps.ifEmpty {
                listOfNotNull(selectionInput.chatDirectTargetIp)
            }
        )
        val plan = when (decision) {
            is P2pOutboundDecision.Blocked -> {
                return P2pOutboundOrchestrationResult(
                    feedback = P2pFeedbackMessage(decision.message, isError = true)
                )
            }
            is P2pOutboundDecision.Ready -> decision.plan
        }

        val connection = selectionInput.outboundContext.connection
        val isWifiDirectOwner = selectionInput.activeConnectionMode == ConnectionMode.WIFI_DIRECT &&
            connection?.groupFormed == true &&
            connection.isGroupOwner
        val ownerIp = connection?.groupOwnerAddress?.trim().takeUnless { it.isNullOrBlank() }
        val selectedTargets = selectionInput.chatDirectTargets.associateBy { it.ip }

        if (
            selectionInput.activeConnectionMode == ConnectionMode.WIFI_DIRECT &&
            plan.includeFiles &&
            !canSendDirectWifiFiles(
                isGroupOwner = isWifiDirectOwner,
                ownerIp = ownerIp,
                targetIps = plan.targetIps
            )
        ) {
            return P2pOutboundOrchestrationResult(
                feedback = P2pFeedbackMessage(
                    message = if (plan.targetIps.size > 1) {
                        appString(R.string.pr_direct_host_file_limit)
                    } else {
                        appString(R.string.pr_direct_client_file_limit)
                    },
                    isError = true
                )
            )
        }

        plan.message?.let { message ->
            plan.targetIps.forEach { targetIp ->
                val resolvedTarget = selectedTargets[targetIp]
                val targetLabel = resolvedTarget?.label ?: targetIp
                val relayViaOwner = shouldRelayDirectMessageViaOwner(
                    activeConnectionMode = selectionInput.activeConnectionMode,
                    isGroupOwner = isWifiDirectOwner,
                    ownerIp = ownerIp,
                    targetIp = targetIp
                )

                if (relayViaOwner) {
                    backend.sendMessage(
                        targetIp = ownerIp.orEmpty(),
                        token = selectionInput.sessionToken,
                        pin = selectionInput.sessionPin,
                        deviceLabel = selectionInput.deviceLabel,
                        message = ChatMessageScopeCodec.encodeDirectRelayRequest(
                            textRaw = message,
                            senderId = localDeviceId,
                            senderLabel = selectionInput.deviceLabel,
                            targetPeerId = resolvedTarget?.peerId,
                            targetIp = targetIp,
                            targetLabel = targetLabel
                        ),
                        peerLabelOverride = targetLabel,
                        scope = ChatMessageScope.DIRECT
                    )
                } else {
                    backend.sendMessage(
                        targetIp = targetIp,
                        token = selectionInput.sessionToken,
                        pin = selectionInput.sessionPin,
                        deviceLabel = selectionInput.deviceLabel,
                        message = message,
                        peerLabelOverride = targetLabel,
                        scope = ChatMessageScope.DIRECT
                    )
                }
            }
        }

        if (plan.includeFiles) {
            plan.targetIps.forEach { targetIp ->
                queueSelectedFiles(selectionInput, targetIp)
            }
            shareImportPresenter.markDirectComposerFilesQueued(selectionInput.selectedFiles.size * plan.targetIps.size)
        }

        return P2pOutboundOrchestrationResult(
            feedback = if (plan.includeFiles || plan.targetIps.size > 1) P2pFeedbackMessage(plan.feedbackMessage) else null,
            clearChatDraft = plan.message != null
        )
    }

    private fun shouldRelayDirectMessageViaOwner(
        activeConnectionMode: ConnectionMode,
        isGroupOwner: Boolean,
        ownerIp: String?,
        targetIp: String
    ): Boolean {
        return activeConnectionMode == ConnectionMode.WIFI_DIRECT &&
            !isGroupOwner &&
            !ownerIp.isNullOrBlank() &&
            targetIp != ownerIp
    }

    private fun canSendDirectWifiFiles(
        isGroupOwner: Boolean,
        ownerIp: String?,
        targetIps: List<String>
    ): Boolean {
        if (targetIps.isEmpty()) return false
        return if (isGroupOwner) {
            true
        } else {
            targetIps.size == 1 && !ownerIp.isNullOrBlank() && targetIps.first() == ownerIp
        }
    }

    private fun queueSelectedFiles(
        input: P2pOutboundOrchestrationInput,
        targetIp: String
    ) {
        input.selectedFiles.forEach { item ->
            backend.sendFile(
                fileUri = item.uri,
                fileName = item.name,
                targetIp = targetIp,
                token = input.sessionToken,
                pin = input.sessionPin,
                deviceLabel = input.deviceLabel
            )
        }
    }
}
