package com.example.wifidrop

import kotlinx.coroutines.Job

/** Called under the queue lock. Cancel the returned worker only after releasing that lock. */
internal inline fun MutableMap<String, PendingMessageTask>.detachMessageTasks(
    activeId: String?,
    worker: Job?,
    matches: (PendingMessageTask) -> Boolean
): Pair<List<PendingMessageTask>, Job?> {
    val detached = values.filter(matches)
    detached.forEach { remove(it.id) }
    return detached to worker.takeIf { detached.any { task -> task.id == activeId } }
}

/**
 * A removed or replaced task has lost permission to publish a result or schedule a retry.
 * The check and all resulting queue/store writes share the cancellation lock.
 */
internal inline fun <T : Any, R> withCurrentMessageTask(
    lock: Any,
    pending: Map<String, T>,
    taskId: String,
    expected: T,
    action: () -> R
): R? = synchronized(lock) {
    if (pending[taskId] !== expected) null else action()
}
