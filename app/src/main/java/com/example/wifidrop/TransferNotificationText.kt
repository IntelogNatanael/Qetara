package com.example.wifidrop

internal fun buildTransferNotificationText(
    state: TransferRuntimeState,
    overrideText: String? = null
): String {
    return overrideText ?: when {
        state.paused -> appString(R.string.rt_transfers_paused)
        state.sending -> {
            if (state.sendActiveCount > 0) {
                val pct = (state.sendProgress * 100).toInt().coerceIn(0, 100)
                appQuantityString(
                    R.plurals.rt_notification_sending_files, state.sendActiveCount,
                    state.sendActiveCount, pct, formatTransferRate(state.sendAverageBps)
                )
            } else {
                val pending = state.sendQueue.count {
                    it.status == SendQueueStatus.QUEUED || it.status == SendQueueStatus.PAUSED
                }
                appQuantityString(R.plurals.rt_pending_files, pending, pending)
            }
        }

        state.receiving -> {
            val progress = state.receiverProgress
            if (progress != null) {
                val pct = (progress * 100).toInt().coerceIn(0, 100)
                appString(R.string.rt_notification_receiving, pct, formatTransferRate(state.receiverAverageBps))
            } else {
                state.receiverFileName?.takeIf { it.isNotBlank() }
                    ?.let { appString(R.string.rt_receiving_file, it) }
                    ?: appString(R.string.rt_preparing_receive)
            }
        }

        state.receiverListening -> appString(R.string.rt_waiting_files)

        state.pendingMessageCount > 0 -> {
            appQuantityString(R.plurals.rt_queued_messages, state.pendingMessageCount, state.pendingMessageCount)
        }

        else -> appString(R.string.rt_qetara_ready)
    }
}

/** A synchronous gate: completion/cancellation never leaves queued progress to publish later. */
internal class ReceiveProgressNotificationThrottle(private val intervalMs: Long = 1_000L) {
    private var lastPublishedAtMs: Long? = null

    init {
        require(intervalMs > 0L)
    }

    @Synchronized
    fun shouldPublish(nowMs: Long): Boolean {
        val previous = lastPublishedAtMs
        if (previous != null && nowMs >= previous && nowMs - previous < intervalMs) return false
        lastPublishedAtMs = nowMs
        return true
    }

    @Synchronized
    fun reset() {
        lastPublishedAtMs = null
    }
}

internal fun formatTransferRate(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return appString(R.string.rt_rate_bytes, 0)
    val kb = bytesPerSec / 1024.0
    if (kb < 1024) return appString(R.string.rt_rate_kilobytes, kb)
    val mb = kb / 1024.0
    if (mb < 1024) return appString(R.string.rt_rate_megabytes, mb)
    val gb = mb / 1024.0
    return appString(R.string.rt_rate_gigabytes, gb)
}
