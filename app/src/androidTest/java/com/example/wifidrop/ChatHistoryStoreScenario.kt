package com.example.wifidrop

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import java.util.UUID

/** Exercise the real on-disk stores without opening the user's history or sending anything. */
internal fun assertLocalHistorySelection(base: Context) {
    val prefix = "qa-history-" + UUID.randomUUID()
    val files = mutableSetOf<String>()
    val isolated = object : ContextWrapper(base) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val scoped = "$prefix-$name"
            files += scoped
            return base.getSharedPreferences(scoped, Context.MODE_PRIVATE)
        }
    }
    fun append(id: String, scope: ChatMessageScope, time: Long) {
        val task = PendingMessageTask(
            id = "task-$id", chatMessageId = id, targetIp = "192.0.2.18", peerLabel = "QA",
            scope = scope, message = "Test $id", token = "TEST2026", pin = "456789",
            clientId = "qa-client", deviceLabel = "Android", createdAtMs = time
        )
        ChatMessageStore.append(isolated, ChatMessageEntry(
            id, ChatMessageDirection.OUTGOING, scope, ChatMessageStatus.QUEUED,
            task.message, time, task.peerLabel, task.targetIp, null
        ))
        PendingMessageStore.upsert(isolated, task)
        if (scope == ChatMessageScope.GLOBAL_LAN) {
            GlobalLanOutboxStore.upsert(isolated, GlobalLanOutboxEntry(id, task.message, time, listOf("pc")))
        }
    }
    fun remove(scope: ChatMessageScope, selection: Set<String>): Set<String> {
        val removed = ChatMessageStore.removeSelection(isolated, scope, selection)
        PendingMessageStore.removeSelection(isolated, removed)
        GlobalLanOutboxStore.removeSelection(isolated, removed)
        return removed
    }
    fun verify(expected: Set<String>, outbox: Set<String>) {
        check(ChatMessageStore.list(isolated).map { it.id }.toSet() == expected)
        check(PendingMessageStore.list(isolated).map { it.chatMessageId }.toSet() == expected)
        check(GlobalLanOutboxStore.list(isolated).map { it.chatMessageId }.toSet() == outbox)
    }
    try {
        val now = System.currentTimeMillis()
        append("direct", ChatMessageScope.DIRECT, now)
        append("channel", ChatMessageScope.GLOBAL_LAN, now)
        val snapshot = ChatMessageStore.list(isolated).map { it.id }.toSet()
        // Same timestamp: using a clock cutoff instead of exact IDs would lose these messages.
        append("late-direct", ChatMessageScope.DIRECT, now)
        append("late-channel", ChatMessageScope.GLOBAL_LAN, now)
        verify(setOf("direct", "channel", "late-direct", "late-channel"), setOf("channel", "late-channel"))
        check(remove(ChatMessageScope.DIRECT, snapshot) == setOf("direct"))
        verify(setOf("channel", "late-direct", "late-channel"), setOf("channel", "late-channel"))
        check(remove(ChatMessageScope.DIRECT, snapshot).isEmpty())
        check(remove(ChatMessageScope.GLOBAL_LAN, snapshot) == setOf("channel"))
        verify(setOf("late-direct", "late-channel"), setOf("late-channel"))
        // A peer announcement may already have read the outbox when the user confirms deletion.
        val queued = mutableListOf<String>()
        fun announce(id: String, peer: String) {
            GlobalLanOutboxStore.dispatchIfPending(isolated, id, peer) { queued += it.chatMessageId }
        }
        announce("channel", "new-pc")
        check(queued.isEmpty())
        announce("late-channel", "new-pc")
        announce("late-channel", "new-pc")
        announce("late-channel", "another-pc")
        check(queued == listOf("late-channel", "late-channel"))
        check(GlobalLanOutboxStore.list(isolated).single().dispatchedPeerIds == listOf("pc", "new-pc", "another-pc"))
    } finally {
        check(files.map { base.deleteSharedPreferences(it) }.all { it })
    }
}
