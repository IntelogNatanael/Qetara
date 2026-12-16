package com.example.wifidrop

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
