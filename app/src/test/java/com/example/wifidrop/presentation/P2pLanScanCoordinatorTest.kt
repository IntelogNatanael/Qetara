package com.example.wifidrop.presentation

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P2pLanScanCoordinatorTest {
    @Test
    fun cancellingAutomaticDiscoveryStopsItsChildButKeepsNetworkObservationAlive() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val started = CompletableDeferred<Unit>()
        val interrupted = CompletableDeferred<Unit>()
        val loopContinued = CompletableDeferred<Boolean>()
        val automaticLoop = launch(start = CoroutineStart.UNDISPATCHED) {
            coordinator.start(CoroutineScope(currentCoroutineContext()), onFinished = {}) {
                started.complete(Unit)
                try {
                    CompletableDeferred<Unit>().await()
                } finally {
                    interrupted.complete(Unit)
                }
            }!!.join()
            loopContinued.complete(currentCoroutineContext().isActive)
        }

        started.await()
        assertTrue(coordinator.cancel {})
        interrupted.await()
        assertTrue(loopContinued.await())
        automaticLoop.join()

        var manualResult = false
        coordinator.start(this, onFinished = {}) { attempt ->
            coordinator.publish(attempt) { manualResult = true }
        }!!.join()
        assertTrue(manualResult)
    }

    @Test
    fun manualRequestDuringAutomaticDiscoveryDoesNotStartAnotherScan() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var requests = 0
        val automatic = coordinator.start(this, onFinished = {}) {
            requests++
            started.complete(Unit)
            release.await()
        }!!
        started.await()

        assertNull(coordinator.start(this, onFinished = {}) { requests++ })
        assertEquals(1, requests)
        release.complete(Unit)
        automatic.join()
        coordinator.start(this, onFinished = {}) { requests++ }!!.join()
        assertEquals(2, requests)
    }

    @Test
    fun cancelledLateResultsAndCleanupCannotOverwriteTheReplacementScan() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val oldStarted = CompletableDeferred<Unit>()
        val releaseOld = CompletableDeferred<Unit>()
        val newStarted = CompletableDeferred<Unit>()
        val releaseNew = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        var scanning = false
        var latePublicationAccepted = true
        val old = coordinator.start(this, onFinished = { scanning = false; events += "old finished" }) { attempt ->
            coordinator.publish(attempt) { scanning = true }
            // Model a socket/provider which drains after cancellation instead of stopping promptly.
            withContext(NonCancellable) {
                oldStarted.complete(Unit)
                releaseOld.await()
                latePublicationAccepted = coordinator.publish(attempt) {
                    events += "old peer"
                    events += "old suggested target"
                }
            }
        }!!
        oldStarted.await()
        assertTrue(coordinator.cancel { scanning = false; events += "cancelled" })

        val fresh = coordinator.start(this, onFinished = { scanning = false; events += "new finished" }) { attempt ->
            coordinator.publish(attempt) { scanning = true }
            newStarted.complete(Unit)
            releaseNew.await()
            coordinator.publish(attempt) { events += "new peer"; events += "new suggested target" }
        }!!
        newStarted.await()
        releaseOld.complete(Unit)
        old.join()

        assertFalse(latePublicationAccepted)
        assertTrue(scanning)
        assertEquals(listOf("cancelled"), events)
        assertNull(coordinator.start(this, onFinished = {}) { events += "duplicate" })
        releaseNew.complete(Unit)
        fresh.join()
        assertFalse(scanning)
        assertEquals(listOf("cancelled", "new peer", "new suggested target", "new finished"), events)
    }

    @Test
    fun lifecycleCancellationFencesOldResultsBeforeItsWorkerFinishes() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val owner = Job()
        val oldStarted = CompletableDeferred<Unit>()
        val releaseOld = CompletableDeferred<Unit>()
        val newStarted = CompletableDeferred<Unit>()
        val releaseNew = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val old = coordinator.start(CoroutineScope(coroutineContext + owner), onFinished = { events += "old finished" }) { attempt ->
            withContext(NonCancellable) {
                oldStarted.complete(Unit)
                releaseOld.await()
                coordinator.publish(attempt) { events += "old peer" }
            }
        }!!
        oldStarted.await()
        owner.cancel()
        val fresh = coordinator.start(this, onFinished = { events += "new finished" }) { attempt ->
            newStarted.complete(Unit)
            releaseNew.await()
            coordinator.publish(attempt) { events += "new peer" }
        }!!
        newStarted.await()
        releaseOld.complete(Unit)
        old.join()
        owner.join()
        assertTrue(events.isEmpty())
        releaseNew.complete(Unit)
        fresh.join()
        assertEquals(listOf("new peer", "new finished"), events)
    }

    @Test
    fun alreadyCancelledOwnerDoesNotLeaveDiscoveryLocked() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val owner = Job().apply { cancel() }
        var cancelledBodyRan = false
        var finished = 0
        coordinator.start(CoroutineScope(coroutineContext + owner), onFinished = { finished++ }) {
            cancelledBodyRan = true
        }!!.join()
        assertFalse(cancelledBodyRan)
        assertEquals(1, finished)

        var published = false
        coordinator.start(this, onFinished = { finished++ }) { attempt ->
            coordinator.publish(attempt) { published = true }
        }!!.join()
        assertTrue(published)
        assertEquals(2, finished)
    }

    @Test
    fun cancellingBeforeTheQueuedBodyStartsStillAllowsAnImmediateRestart() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val events = mutableListOf<String>()
        val queued = coordinator.start(this, onFinished = { events += "old finished" }) {
            events += "old request"
        }!!
        // No suspension has dispatched the first lazy job yet.
        assertTrue(coordinator.cancel { events += "cancelled" })
        val fresh = coordinator.start(this, onFinished = { events += "new finished" }) { attempt ->
            coordinator.publish(attempt) { events += "new peer" }
        }!!
        queued.join()
        fresh.join()
        assertEquals(listOf("cancelled", "new peer", "new finished"), events)
    }

    @Test
    fun lifecycleCancellationRejectsLatePublicationEvenWithoutAReplacement() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        val owner = Job()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var published = false
        var finishedCancelled = false
        val old = coordinator.start(CoroutineScope(coroutineContext + owner), onFinished = { finishedCancelled = it }) { attempt ->
            withContext(NonCancellable) {
                started.complete(Unit)
                release.await()
                coordinator.publish(attempt) { published = true }
            }
        }!!
        started.await()
        owner.cancel()
        release.complete(Unit)
        old.join()
        owner.join()
        assertFalse(published)
        assertTrue(finishedCancelled)
        assertFalse(coordinator.cancel {})
    }

    @Test
    fun cancellingAnIdleCoordinatorPreservesTheCompletedResult() = runBlocking {
        val coordinator = P2pLanScanCoordinator()
        var status = "ready"
        coordinator.start(this, onFinished = {}) { attempt ->
            coordinator.publish(attempt) { status = "found" }
        }!!.join()

        assertFalse(coordinator.cancel { status = "cancelled" })
        assertEquals("found", status)
    }
}
