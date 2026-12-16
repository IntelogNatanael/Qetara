package com.example.wifidrop

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class MessageTaskAdmissionTest {
    private data class Attempt(val message: String)

    @Test fun cancellationWinsOverBothLateSuccessAndLateRetry() {
        for (retry in listOf(false, true)) {
            val lock = Any()
            val task = Attempt("Message")
            val pending = linkedMapOf("task" to task)
            var status = "sending"
            val callbackReady = CountDownLatch(1)
            val executor = Executors.newSingleThreadExecutor()
            try {
                val callback = synchronized(lock) {
                    val waiting = executor.submit(Callable {
                        callbackReady.countDown()
                        withCurrentMessageTask(lock, pending, "task", task) {
                            status = if (retry) "queued" else "sent"
                            if (retry) pending["task"] = task.copy()
                            true
                        }
                    })
                    assertTrue(callbackReady.await(3, TimeUnit.SECONDS))
                    pending.remove("task")
                    status = "canceled"
                    waiting
                }
                assertNull(callback.get(3, TimeUnit.SECONDS))
                assertEquals("canceled", status)
                assertTrue(pending.isEmpty())
            } finally {
                executor.shutdownNow()
            }
        }
    }

    @Test fun replacingAnAttemptRejectsItsOldResultEvenWhenItsContentsMatch() {
        val task = Attempt("Message")
        val replacement = task.copy()
        val pending = linkedMapOf("task" to replacement)
        assertNull(withCurrentMessageTask(Any(), pending, "task", task) {
            fail("A prior attempt must not remove the replacement")
        })
        assertSame(replacement, pending["task"])
    }

    @Test fun normalCompletionIsCommittedOnceAndNeverRecreatesRemovedWork() {
        val lock = Any()
        val task = Attempt("Message")
        val pending = linkedMapOf("task" to task)
        var receipts = 0
        repeat(2) {
            withCurrentMessageTask(lock, pending, "task", task) {
                receipts++
                pending.remove("task")
            }
        }
        assertEquals(1, receipts)
        assertTrue(pending.isEmpty())
    }

    @Test fun cancelingAnotherMessageDoesNotInvalidateTheRunningAttempt() {
        val active = Attempt("Active")
        val pending = linkedMapOf("active" to active, "other" to Attempt("Other"))
        pending.remove("other")
        assertEquals("Active", withCurrentMessageTask(Any(), pending, "active", active) { active.message })
    }
}
