package com.example.wifidrop

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ChannelDeliverySummaryTest : LocalizedResourcesTest() {
    @Test fun publicationWithoutRecipientsRemainsLocalAndLaterParticipantsAddPendingWork() {
        val local = ChannelDeliverySummary()
        assertEquals(0, local.totalCount)
        assertEquals("Publicado en este equipo. Aún no se ha enviado a otros equipos.", channelDeliverySummaryText(local))
        val first = local.queued("first").completed("first", ChannelDeliveryOutcome.DELIVERED)
        val later = first.queued("later")
        assertEquals(1, later.deliveredCount)
        assertEquals(1, later.pendingCount)
        assertEquals(2, later.totalCount)
        assertEquals(ChatMessageStatus.PUBLISHED, message(later).status)
    }

    @Test fun retriesDoNotAddRecipientsAndTerminalCallbacksAreIdempotent() {
        var summary = ChannelDeliverySummary().queued("sent").queued("failed").queued("canceled").queued("pending")
        summary = summary.queued("failed") // Same transport task across automatic retries.
        repeat(2) {
            summary = summary.completed("sent", ChannelDeliveryOutcome.DELIVERED)
                .completed("failed", ChannelDeliveryOutcome.FAILED)
                .completed("canceled", ChannelDeliveryOutcome.CANCELED)
        }
        assertEquals(4, summary.totalCount)
        assertEquals(1, summary.deliveredCount)
        assertEquals(1, summary.failedCount)
        assertEquals(1, summary.canceledCount)
        assertEquals(setOf("pending"), summary.pendingTaskIds)
        assertEquals("Confirmado en 1 equipo · 1 pendiente · 1 sin confirmar · 1 cancelado", channelDeliverySummaryText(summary))
        useAppLocale("en")
        assertEquals("Confirmed on 1 device · 1 pending · 1 unconfirmed · 1 canceled", channelDeliverySummaryText(summary))
    }

    @Test fun summaryRoundTripsWithoutKeepingIdentifiersOfCompletedTasks() {
        val summary = ChannelDeliverySummary().queued("private-completed-id").queued("pending")
            .completed("private-completed-id", ChannelDeliveryOutcome.DELIVERED)
        val json = summary.toJson().toString()
        assertFalse(json.contains("private-completed-id"))
        assertEquals(summary, readChannelDelivery(JSONObject(json)))
        assertNull(readChannelDelivery(null)) // Existing chat_json records do not have this property.
        val restored = readChannelDelivery(JSONObject("""{"delivered":-1,"pending_tasks":["x","x",""]}"""))!!
        assertEquals(0, restored.deliveredCount)
        assertEquals(setOf("x"), restored.pendingTaskIds)
    }

    @Test fun restartKeepsRetriesButDropsAnOlderPendingRecordAfterAConfirmedCompletion() {
        val summary = ChannelDeliverySummary().queued("done").queued("retry")
            .completed("done", ChannelDeliveryOutcome.DELIVERED)
        val retry = task("retry").copy(retriesUsed = 2, nextAttemptAtMs = 9_000)
        val restored = reconcileChannelDeliveryHistory(listOf(message(summary)), listOf(task("done"), retry))
        assertEquals(listOf(retry), restored.pending)
        assertEquals(summary, restored.messages.single().channelDelivery)
        assertEquals(ChatMessageStatus.PUBLISHED, restored.messages.single().status)
    }

    @Test fun interruptedAdmissionIsUnconfirmedAndDoesNotRemainPendingForever() {
        val summary = ChannelDeliverySummary().queued("never-persisted").queued("available")
        val restored = reconcileChannelDeliveryHistory(listOf(message(summary)), listOf(task("available")))
        val after = restored.messages.single().channelDelivery!!
        assertEquals(1, after.failedCount)
        assertEquals(setOf("available"), after.pendingTaskIds)
        assertEquals(0, after.deliveredCount)
        // Repeated service starts must not keep increasing the missing-task count.
        assertEquals(restored, reconcileChannelDeliveryHistory(restored.messages, restored.pending))
    }

    @Test fun legacyPublicationsAndControlTasksKeepTheirExistingQueueSemantics() {
        val legacy = message(null)
        val direct = task("direct").copy(scope = ChatMessageScope.DIRECT, trackChatStatus = true)
        val control = task("control").copy(chatMessageId = "system_control")
        val pending = listOf(task("legacy"), direct, control)
        val restored = reconcileChannelDeliveryHistory(listOf(legacy), pending)
        assertEquals(pending, restored.pending)
        assertEquals(legacy, restored.messages.single())
    }

    @Test fun pluralSummariesNeverDescribeUnconfirmedWorkAsDelivered() {
        val summary = ChannelDeliverySummary(deliveredCount = 2, failedCount = 3, canceledCount = 2,
            pendingTaskIds = setOf("a", "b"))
        assertEquals("Confirmado en 2 equipos · 2 pendientes · 3 sin confirmar · 2 cancelados", channelDeliverySummaryText(summary))
        useAppLocale("en")
        assertEquals("Confirmed on 2 devices · 2 pending · 3 unconfirmed · 2 canceled", channelDeliverySummaryText(summary))
    }

    private fun message(delivery: ChannelDeliverySummary?) = ChatMessageEntry(
        id = "message", direction = ChatMessageDirection.OUTGOING, scope = ChatMessageScope.GLOBAL_LAN,
        status = ChatMessageStatus.PUBLISHED, text = "Published text", timestampMs = 1,
        peerLabel = "Channel", peerIp = null, errorCause = null, channelDelivery = delivery
    )

    private fun task(id: String) = PendingMessageTask(
        id = id, chatMessageId = "message", targetIp = "192.0.2.20", peerLabel = "Peer",
        scope = ChatMessageScope.GLOBAL_LAN, message = "Published text", token = "not-used", pin = "not-used",
        clientId = "local", deviceLabel = "Local", trackChatStatus = false
    )
}
