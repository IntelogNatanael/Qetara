package com.example.wifidrop.presentation

enum class P2pAttachmentContext { FILES, DIRECT_CHAT, CHANNEL }

data class P2pAttachmentDraft<T>(
    val files: List<T> = emptyList(),
    val status: String = ""
) {
    /** Remove the item that was shown, never a new neighbour that moved into its index. */
    fun without(item: T, selectedLabel: (Int) -> String): P2pAttachmentDraft<T> {
        val index = files.indexOf(item)
        if (index < 0) return this
        val remaining = files.toMutableList().apply { removeAt(index) }
        return if (remaining.isEmpty()) P2pAttachmentDraft()
            else copy(files = remaining, status = selectedLabel(remaining.size))
    }
}

internal fun <T, K> mergeAttachmentFiles(
    existing: List<T>,
    added: List<T>,
    keyOf: (T) -> K
): List<T> = buildList(existing.size + added.size) {
    val seen = hashSetOf<K>()
    (existing + added).forEach { item ->
        if (seen.add(keyOf(item))) add(item)
    }
}

/** Each composer owns its selection; changing screens never moves files between audiences. */
data class P2pAttachmentDrafts<T>(
    val activeContext: P2pAttachmentContext = P2pAttachmentContext.FILES,
    val drafts: Map<P2pAttachmentContext, P2pAttachmentDraft<T>> = emptyMap()
) {
    fun draft(context: P2pAttachmentContext = activeContext): P2pAttachmentDraft<T> =
        drafts[context] ?: P2pAttachmentDraft()

    fun select(context: P2pAttachmentContext): P2pAttachmentDrafts<T> = copy(activeContext = context)

    fun update(
        context: P2pAttachmentContext,
        transform: (P2pAttachmentDraft<T>) -> P2pAttachmentDraft<T>
    ): P2pAttachmentDrafts<T> = copy(drafts = drafts + (context to transform(draft(context))))
}
