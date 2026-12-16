package com.example.wifidrop.presentation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One cancellable owner for both automatic and explicitly requested LAN discovery. */
internal class P2pLanScanCoordinator {
    internal class Attempt {
        lateinit var job: Job
    }

    private val lock = Any()
    private var active: Attempt? = null

    fun start(
        scope: CoroutineScope,
        onFinished: (cancelled: Boolean) -> Unit,
        scan: suspend (Attempt) -> Unit
    ): Job? {
        val attempt = synchronized(lock) {
            // A cancelled worker can still be draining. It must not block a fresh search.
            if (active?.job?.isCancelled == false) return null
            Attempt().also { next ->
                next.job = scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        scan(next)
                    } finally {
                        finish(next, onFinished)
                    }
                }
                active = next
            }
        }
        // Also release ownership when a cancelled parent prevents the lazy body from starting.
        attempt.job.invokeOnCompletion { finish(attempt, onFinished) }
        attempt.job.start()
        return attempt.job
    }

    fun publish(attempt: Attempt, action: () -> Unit): Boolean = synchronized(lock) {
        if (active !== attempt || !attempt.job.isActive) return false
        action()
        true
    }

    fun cancel(onCancelled: () -> Unit): Boolean {
        val job = synchronized(lock) {
            val attempt = active ?: return false
            // Fence results before cancellation: a socket/provider may return late.
            active = null
            onCancelled()
            attempt.job
        }
        job.cancel(CancellationException("cancelado por usuario"))
        return true
    }

    private fun finish(attempt: Attempt, onFinished: (cancelled: Boolean) -> Unit) = synchronized(lock) {
        if (active === attempt) {
            active = null
            onFinished(attempt.job.isCancelled)
        }
    }
}
