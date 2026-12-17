package com.example.wifidrop.protocol.flash

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Distinct ports on one loopback address exercise real UDP even on hosts without loopback aliases. */
class FlashDiscoveryRetryTest {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private data class Query(val nonce: String, val sourcePort: Int)

    private fun fixture(
        targets: (Int) -> List<String> = { listOf(loopback.hostAddress) },
        check: (FlashEngine, DatagramSocket, AtomicInteger) -> Unit
    ) {
        DatagramSocket(0, loopback).use { remote ->
            val root = Files.createTempDirectory("flash-udp-retry").toFile()
            val enumerations = AtomicInteger()
            val engine = FlashEngine("UDP test", root, object : FlashListener {}, FlashConfig(
                port = 0, bindAddress = loopback.hostAddress, discoveryPort = remote.localPort,
                discoveryBindPort = 0,
                discoveryBroadcastAddresses = { targets(enumerations.incrementAndGet()) }
            ))
            try {
                engine.start()
                engine.discover()
                check(engine, remote, enumerations)
            } finally {
                engine.stop()
                root.delete()
            }
        }
    }

    private fun DatagramSocket.receiveQuery(timeout: Int = 5_000): Query {
        soTimeout = timeout
        val frame = DatagramPacket(ByteArray(1024), 1024)
        receive(frame)
        assertEquals(loopback, frame.address)
        assertTrue(frame.port in 1..65535 && frame.port != localPort)
        val input = DataInputStream(ByteArrayInputStream(frame.data, frame.offset, frame.length))
        assertEquals(FLASH_DISCOVER, input.flashKind())
        return Query(input.readUTF().also { input.requireEnd() }, frame.port)
    }

    private fun DatagramSocket.reply(engine: FlashEngine, query: Query) {
        val peer = FlashPeer(UUID.randomUUID().toString(), "Test", loopback.hostAddress, 8989,
            System.currentTimeMillis() + 60_000)
        val bytes = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { it.flashHeader(FLASH_ANNOUNCE); it.writeUTF(query.nonce); writeFlashPeer(it, peer) }
        }.toByteArray()
        send(DatagramPacket(bytes, bytes.size, loopback, query.sourcePort))
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (engine.snapshot().search?.phase != FlashSearchPhase.FOUND && System.nanoTime() < deadline) {
            Thread.sleep(10)
        }
        assertEquals(peer.id, engine.snapshot().peers.single().id)
        assertEquals(FlashSearchPhase.FOUND, engine.snapshot().search?.phase)
    }

    private fun DatagramSocket.expectSilence() {
        assertFailsWith<SocketTimeoutException> { receiveQuery(FLASH_QUERY_RETRY_MS.toInt() + 600) }
    }

    @Test fun listenerOverrideIsOptionalAndAcceptsOnlyValidPorts() {
        assertNull(FlashConfig().copy(discoveryPort = 40_000).discoveryBindPort)
        assertFailsWith<IllegalArgumentException> { FlashConfig(discoveryBindPort = -1) }
        assertFailsWith<IllegalArgumentException> { FlashConfig(discoveryBindPort = 65_536) }
        assertFailsWith<IllegalArgumentException> { FlashConfig(discoveryPort = 0) }
    }

    @Test fun firstDatagramLostThenSameNonceSucceedsWithoutAnotherSearch() = fixture { engine, remote, calls ->
        val first = remote.receiveQuery() // No reply, as if the first datagram were lost.
        val second = remote.receiveQuery()
        assertEquals(first, second)
        assertEquals(FlashSearchPhase.SEARCHING, engine.snapshot().search?.phase)
        remote.reply(engine, second)
        remote.expectSilence()
        assertEquals(2, calls.get())
    }

    @Test fun aTimelyAnswerSuppressesTheRetry() = fixture { engine, remote, calls ->
        remote.reply(engine, remote.receiveQuery())
        remote.expectSilence()
        assertEquals(1, calls.get())
    }

    @Test fun explicitLookupSupersedesASilentSearch() = fixture { engine, remote, calls ->
        remote.receiveQuery()
        engine.discoverAt(loopback.hostAddress, engine.snapshot().port)
        remote.expectSilence()
        assertEquals(1, calls.get())
        assertEquals(loopback.hostAddress, engine.snapshot().search?.address)
    }

    @Test fun switchingToAnAddressCancelsEvenAnInitialBroadcastStuckEnumeratingAdapters() {
        val began = CountDownLatch(1)
        val resume = CountDownLatch(1)
        fixture(targets = {
            began.countDown()
            check(resume.await(5, TimeUnit.SECONDS))
            listOf(loopback.hostAddress)
        }) { engine, remote, calls ->
            try {
                assertTrue(began.await(5, TimeUnit.SECONDS))
                engine.discoverAt(loopback.hostAddress, engine.snapshot().port)
            } finally {
                resume.countDown()
            }
            remote.expectSilence()
            assertEquals(1, calls.get())
            assertEquals(loopback.hostAddress, engine.snapshot().search?.address)
        }
    }

    @Test fun closingFlashSuppressesAQueuedRetry() = fixture { engine, remote, calls ->
        remote.receiveQuery()
        engine.stop()
        remote.expectSilence()
        assertEquals(1, calls.get())
    }

    @Test fun explicitInitialDenialNeverRetries() = fixture(
        targets = { throw SocketException("Permission denied") }
    ) { engine, remote, calls ->
        remote.expectSilence()
        assertEquals(1, calls.get())
        assertEquals(FlashSearchPhase.FAILED, engine.snapshot().search?.phase)
        assertEquals("network_access_denied", engine.snapshot().search?.failureCode)
    }

    @Test fun changedNetworkDoesNotReceiveTheOldSearch() = fixture(
        // Both spellings reach this very socket. A retry to the new target would be observable.
        targets = { if (it == 1) listOf(loopback.hostAddress) else listOf("::ffff:${loopback.hostAddress}") }
    ) { engine, remote, calls ->
        assertEquals(loopback, InetAddress.getByName("::ffff:${loopback.hostAddress}"))
        remote.receiveQuery()
        remote.expectSilence()
        assertEquals(2, calls.get())
        assertEquals(FlashSearchPhase.SEARCHING, engine.snapshot().search?.phase)
    }

    @Test fun failedRetryCannotDiscardALateAnswerToTheOriginalDatagram() {
        val failed = LinkedBlockingQueue<Boolean>()
        fixture(targets = {
            if (it > 1) {
                failed.add(true)
                throw SocketException("Permission denied")
            }
            listOf(loopback.hostAddress)
        }) { engine, remote, calls ->
            val first = remote.receiveQuery()
            assertEquals(true, failed.poll(5, TimeUnit.SECONDS))
            remote.reply(engine, first)
            assertEquals(2, calls.get())
        }
    }
}
