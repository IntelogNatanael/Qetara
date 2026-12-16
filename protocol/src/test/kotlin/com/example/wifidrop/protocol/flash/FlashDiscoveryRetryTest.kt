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
import kotlin.test.assertTrue

/** Two unicast loopback endpoints exercise real UDP without broadcasting on the machine's LAN. */
class FlashDiscoveryRetryTest {
    private val client = InetAddress.getByName("127.0.0.1")
    private val responder = InetAddress.getByName("127.0.0.2")

    private fun fixture(
        targets: (Int) -> List<String> = { listOf(responder.hostAddress) },
        check: (FlashEngine, DatagramSocket, AtomicInteger) -> Unit
    ) {
        DatagramSocket(0, responder).use { remote ->
            val root = Files.createTempDirectory("flash-udp-retry").toFile()
            val enumerations = AtomicInteger()
            val engine = FlashEngine("UDP test", root, object : FlashListener {}, FlashConfig(
                port = 0, bindAddress = client.hostAddress, discoveryPort = remote.localPort,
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

    private fun DatagramSocket.receiveQuery(timeout: Int = 5_000): String {
        soTimeout = timeout
        val frame = DatagramPacket(ByteArray(1024), 1024)
        receive(frame)
        assertEquals(client, frame.address)
        assertEquals(localPort, frame.port)
        val input = DataInputStream(ByteArrayInputStream(frame.data, frame.offset, frame.length))
        assertEquals(FLASH_DISCOVER, input.flashKind())
        return input.readUTF().also { input.requireEnd() }
    }

    private fun DatagramSocket.reply(engine: FlashEngine, nonce: String) {
        val peer = FlashPeer(UUID.randomUUID().toString(), "Test", responder.hostAddress, 8989,
            System.currentTimeMillis() + 60_000)
        val bytes = ByteArrayOutputStream().apply {
            DataOutputStream(this).use { it.flashHeader(FLASH_ANNOUNCE); it.writeUTF(nonce); writeFlashPeer(it, peer) }
        }.toByteArray()
        send(DatagramPacket(bytes, bytes.size, client, localPort))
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
        engine.discoverAt(client.hostAddress, engine.snapshot().port)
        remote.expectSilence()
        assertEquals(1, calls.get())
        assertEquals(client.hostAddress, engine.snapshot().search?.address)
    }

    @Test fun switchingToAnAddressCancelsEvenAnInitialBroadcastStuckEnumeratingAdapters() {
        val began = CountDownLatch(1)
        val resume = CountDownLatch(1)
        fixture(targets = {
            began.countDown()
            check(resume.await(5, TimeUnit.SECONDS))
            listOf(responder.hostAddress)
        }) { engine, remote, calls ->
            try {
                assertTrue(began.await(5, TimeUnit.SECONDS))
                engine.discoverAt(client.hostAddress, engine.snapshot().port)
            } finally {
                resume.countDown()
            }
            remote.expectSilence()
            assertEquals(1, calls.get())
            assertEquals(client.hostAddress, engine.snapshot().search?.address)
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
        targets = { if (it == 1) listOf(client.hostAddress) else listOf(responder.hostAddress) }
    ) { engine, remote, calls ->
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
            listOf(responder.hostAddress)
        }) { engine, remote, calls ->
            val first = remote.receiveQuery()
            assertEquals(true, failed.poll(5, TimeUnit.SECONDS))
            remote.reply(engine, first)
            assertEquals(2, calls.get())
        }
    }
}
