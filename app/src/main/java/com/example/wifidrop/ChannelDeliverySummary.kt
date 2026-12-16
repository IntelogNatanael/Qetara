package com.example.wifidrop

import org.json.JSONArray
import org.json.JSONObject

internal enum class ChannelDeliveryOutcome { DELIVERED, FAILED, CANCELED }

/** Publication remains local. These counts describe only distribution attempts already queued. */
data class ChannelDeliverySummary(
    val deliveredCount: Int = 0,
    val failedCount: Int = 0,
    val canceledCount: Int = 0,
    // Keep identifiers only while work is pending, so terminal callbacks are idempotent.
    val pendingTaskIds: Set<String> = emptySet()
) {
    val pendingCount: Int get() = pendingTaskIds.size
    val totalCount: Int get() = deliveredCount + failedCount + canceledCount + pendingCount

    internal fun queued(taskId: String): ChannelDeliverySummary =
        copy(pendingTaskIds = pendingTaskIds + taskId)

    internal fun completed(taskId: String, outcome: ChannelDeliveryOutcome): ChannelDeliverySummary {
        if (taskId !in pendingTaskIds) return this
        return copy(
            deliveredCount = deliveredCount + if (outcome == ChannelDeliveryOutcome.DELIVERED) 1 else 0,
            failedCount = failedCount + if (outcome == ChannelDeliveryOutcome.FAILED) 1 else 0,
            canceledCount = canceledCount + if (outcome == ChannelDeliveryOutcome.CANCELED) 1 else 0,
            pendingTaskIds = pendingTaskIds - taskId
        )
    }

    /** A missing persisted task cannot remain pending indefinitely or be reported as delivered. */
    internal fun reconcile(restoredTaskIds: Set<String>): ChannelDeliverySummary {
        val retained = pendingTaskIds.intersect(restoredTaskIds)
        return copy(failedCount = failedCount + pendingTaskIds.size - retained.size, pendingTaskIds = retained)
    }
}

internal fun ChannelDeliverySummary.toJson(): JSONObject = JSONObject()
    .put("delivered", deliveredCount)
    .put("failed", failedCount)
    .put("canceled", canceledCount)
    .put("pending_tasks", JSONArray(pendingTaskIds.toList()))

internal fun readChannelDelivery(json: JSONObject?): ChannelDeliverySummary? = json?.let { delivery ->
    val pending = delivery.optJSONArray("pending_tasks")
    ChannelDeliverySummary(
        deliveredCount = delivery.optInt("delivered", 0).coerceAtLeast(0),
        failedCount = delivery.optInt("failed", 0).coerceAtLeast(0),
        canceledCount = delivery.optInt("canceled", 0).coerceAtLeast(0),
        pendingTaskIds = buildSet {
            for (index in 0 until (pending?.length() ?: 0)) {
                pending?.optString(index)?.trim()?.take(80)?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }
    )
}

internal data class ChannelDeliveryRestore(
    val messages: List<ChatMessageEntry>,
    val pending: List<PendingMessageTask>
)

internal fun reconcileChannelDeliveryHistory(
    messages: List<ChatMessageEntry>, pending: List<PendingMessageTask>
): ChannelDeliveryRestore {
    val summaries = messages.associate { it.id to it.channelDelivery }
    val retained = pending.filter { task ->
        val delivery = summaries[task.chatMessageId]
        task.trackChatStatus || task.scope != ChatMessageScope.GLOBAL_LAN || delivery == null ||
            task.id in delivery.pendingTaskIds
    }
    val idsByMessage = retained.groupBy { it.chatMessageId }.mapValues { (_, tasks) -> tasks.map { it.id }.toSet() }
    val reconciled = messages.map { entry ->
        entry.channelDelivery?.let { summary ->
            entry.copy(channelDelivery = summary.reconcile(idsByMessage[entry.id].orEmpty()))
        } ?: entry
    }
    return ChannelDeliveryRestore(reconciled, retained)
}
