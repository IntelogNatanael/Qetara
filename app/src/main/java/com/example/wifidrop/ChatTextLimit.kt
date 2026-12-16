package com.example.wifidrop

// Keep the existing chat protocol's UTF-16 limit. Flash has its own UTF-8 byte budget.
internal const val CHAT_MAX_LENGTH = 2_000
internal const val CHAT_COUNT_THRESHOLD = 1_800

/** Reject an oversized edit as a whole. Taking the prefix can delete text after a pasted selection. */
internal fun applyChatEdit(candidate: String, update: (String) -> Unit, onTooLong: () -> Unit) {
    if (candidate.length <= CHAT_MAX_LENGTH) update(candidate) else onTooLong()
}

/** Defensive bound for legacy data, intents and the outbound queue. Keep complete surrogate pairs. */
internal fun String.limitedChatText(): String = limitedUtf16(CHAT_MAX_LENGTH)

internal fun String.limitedUtf16(maxUnits: Int): String {
    require(maxUnits >= 0)
    if (length <= maxUnits) return this
    val end = if (maxUnits > 0 && this[maxUnits - 1].isHighSurrogate()) maxUnits - 1 else maxUnits
    return substring(0, end)
}
