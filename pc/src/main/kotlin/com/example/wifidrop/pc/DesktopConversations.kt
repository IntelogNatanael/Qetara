package com.example.wifidrop.pc

internal fun desktopConversationKey(scope: DesktopChatScope, peerIp: String? = null, peerId: String? = null): String =
    scope.name + ":" + when {
        scope == DesktopChatScope.GLOBAL_LAN -> "*"
        !peerId.isNullOrBlank() -> "id:$peerId"
        else -> "address:${peerIp.orEmpty()}"
    }

/** Address-only observations are retained separately until discovery identifies the device. */
internal fun desktopConversationPeerId(peer: DesktopLanPeer): String? =
    peer.id.takeIf { it.isNotBlank() && it != peer.ip }

internal fun desktopConversationKey(peer: DesktopLanPeer?): String =
    desktopConversationKey(DesktopChatScope.DIRECT, peer?.ip, peer?.let(::desktopConversationPeerId))

internal data class DesktopChatDraft(val text: String = "", val attachmentPath: String = "")

internal data class DesktopChatDraftSnapshot(
    val draft: DesktopChatDraft,
    val textRevision: Long,
    val attachmentRevision: Long
)

/** Ephemeral drafts are scoped to their recipient; sending one never clears another. */
internal class DesktopConversationDrafts(private val capacity: Int = 64) {
    private val drafts = LinkedHashMap<String, DesktopChatDraftSnapshot>()
    private var revision = 0L
    val hasUnsentText: Boolean get() = drafts.values.any { it.draft.text.isNotBlank() }

    /** Move the initial, unaddressed draft once. A shadow copy would outlive the sent message. */
    fun takeUnassigned(): DesktopChatDraft =
        drafts.remove(desktopConversationKey(DesktopChatScope.DIRECT))?.draft ?: DesktopChatDraft()

    fun save(key: String, draft: DesktopChatDraft, attachmentSelected: Boolean = false) {
        val previous = snapshot(key)
        drafts.remove(key)
        if (draft.text.isNotEmpty() || draft.attachmentPath.isNotEmpty()) {
            drafts[key] = DesktopChatDraftSnapshot(
                draft,
                if (previous.draft.text != draft.text) ++revision else previous.textRevision,
                if (attachmentSelected || previous.draft.attachmentPath != draft.attachmentPath) ++revision
                else previous.attachmentRevision
            )
        }
        while (drafts.size > capacity.coerceAtLeast(1)) drafts.remove(drafts.keys.first())
    }

    fun snapshot(key: String): DesktopChatDraftSnapshot =
        drafts[key] ?: DesktopChatDraftSnapshot(DesktopChatDraft(), 0L, 0L)

    fun restore(key: String): DesktopChatDraft = snapshot(key).draft

    fun acknowledgeDelivery(
        key: String, expectedRecipients: Set<String>,
        textRecipients: Set<String>, attachmentRecipients: Set<String>,
        sentText: String?, sentAttachmentPath: String?,
        sentDraft: DesktopChatDraftSnapshot? = null
    ) {
        if (expectedRecipients.isEmpty()) return
        acknowledge(
            key,
            sentText = sentText?.takeIf { textRecipients.containsAll(expectedRecipients) },
            sentAttachmentPath = sentAttachmentPath?.takeIf { attachmentRecipients.containsAll(expectedRecipients) },
            sentDraft = sentDraft
        )
    }

    fun acknowledge(key: String, sentText: String?, sentAttachmentPath: String?, sentDraft: DesktopChatDraftSnapshot? = null) {
        val current = snapshot(key)
        val existing = current.draft
        save(
            key,
            existing.copy(
                text = if (sentText != null && existing.text.trim() == sentText &&
                    (sentDraft == null || current.textRevision == sentDraft.textRevision)) "" else existing.text,
                attachmentPath = if (sentAttachmentPath != null && existing.attachmentPath == sentAttachmentPath &&
                    (sentDraft == null || current.attachmentRevision == sentDraft.attachmentRevision)) "" else existing.attachmentPath
            )
        )
    }
}

internal fun desktopConversationPeers(
    peers: List<DesktopLanPeer>,
    messages: List<DesktopChatEntry>,
    rememberedPeers: List<DesktopLanPeer> = emptyList()
): List<DesktopLanPeer> {
    val known = peers.associateByTo(LinkedHashMap()) { desktopConversationKey(it) }
    rememberedPeers.forEach { peer ->
        val key = desktopConversationKey(peer)
        if (key !in known) known[key] = peer.copy(sessionActive = false, globalLanJoined = false)
    }
    messages.filter { it.scope == DesktopChatScope.DIRECT }.asReversed().forEach { message ->
        val address = message.peerAddress.trim()
        val key = desktopConversationKey(message.scope, address, message.peerId)
        if (address.isNotBlank() && key !in known) {
            known[key] = DesktopLanPeer(
                id = message.peerId ?: address, label = message.peerLabel, ip = address,
                sessionActive = false, trustedByHost = false, globalLanJoined = false,
                lastSeenAtMs = 0L
            )
        }
    }
    return known.values.toList()
}

/** A reused IP must never make an old conversation target a different device. */
internal fun desktopDirectConversationTarget(peers: List<DesktopLanPeer>, selectedPeer: DesktopLanPeer?): DesktopLanPeer? {
    val selectedId = selectedPeer?.let(::desktopConversationPeerId) ?: return null
    return peers.firstOrNull {
        it.sessionActive && it.ip.isNotBlank() && desktopConversationPeerId(it) == selectedId
    }
}

internal fun desktopUpsertLanPeer(peers: List<DesktopLanPeer>, peer: DesktopLanPeer): List<DesktopLanPeer> =
    (peers.filterNot { it.id == peer.id || it.ip == peer.ip } + peer).sortedWith(
        compareByDescending<DesktopLanPeer> { it.globalLanJoined }
            .thenByDescending { it.trustedByHost }
            .thenByDescending { it.lastSeenAtMs }
            .thenBy { it.label }
    )

internal data class DesktopChatCompletionFeedback(
    val phase: DesktopTaskPhase, val status: String, val notice: String? = null
)

/** A completed send belongs to its original conversation, even when another draft is visible. */
internal fun desktopChatCompletionFeedback(
    originKey: String, visibleKey: String, recipientLabel: String,
    phase: DesktopTaskPhase, status: String
): DesktopChatCompletionFeedback = if (originKey == visibleKey) {
    DesktopChatCompletionFeedback(phase, status)
} else {
    DesktopChatCompletionFeedback(
        DesktopTaskPhase.IDLE,
        if (visibleKey == desktopConversationKey(DesktopChatScope.GLOBAL_LAN)) desktopCopy("Conversación del Canal Wi-Fi.", "Wi-Fi channel conversation.")
        else desktopCopy("Escribe un mensaje para este equipo.", "Write a message to this device."),
        "$recipientLabel: $status"
    )
}

internal fun desktopChatActivityFeedback(
    originKey: String, visibleKey: String, sendBusy: Boolean, status: String
): DesktopChatCompletionFeedback = if (sendBusy || originKey != visibleKey) {
    DesktopChatCompletionFeedback(DesktopTaskPhase.IDLE, "", notice = status)
} else DesktopChatCompletionFeedback(DesktopTaskPhase.IDLE, status)
