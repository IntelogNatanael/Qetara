package com.example.wifidrop.protocol.flash

import com.example.wifidrop.protocol.LocalNetworkIssue
import com.example.wifidrop.protocol.isRetryableTransportFailure
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketException
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FlashDiscoveryTest {
    @Test fun explicitNetworkDenialDoesNotStartAutomaticTransportRetries() {
        assertTrue(!isRetryableTransportFailure(SocketException("Permission denied: getsockopt")))
        assertTrue(!isRetryableTransportFailure(java.net.ConnectException("EACCES (Permission denied)")))
        assertTrue(isRetryableTransportFailure(java.net.NoRouteToHostException()))
        assertTrue(isRetryableTransportFailure(java.net.SocketTimeoutException()))
        assertTrue(isRetryableTransportFailure(SocketException("Connection reset")))
        assertTrue(isRetryableTransportFailure(java.io.EOFException()))
        assertTrue(!isRetryableTransportFailure(java.io.FileNotFoundException("Permission denied")))
    }

    @Test fun suggestReceivingOnlyForMissingOrBlockedConnections() {
        val blocked = FlashSearch(address = "192.168.1.10", phase = FlashSearchPhase.FAILED)
        listOf(null, "network_access_denied", "network_unreachable", "discovery_failed").forEach { code ->
            assertTrue(blocked.copy(failureCode = code).suggestReverseLookup)
        }
        listOf("busy", "incompatible", "invalid_address").forEach { code ->
            assertTrue(!blocked.copy(failureCode = code).suggestReverseLookup)
        }
        assertTrue(!blocked.copy(phase = FlashSearchPhase.SEARCHING).suggestReverseLookup)
        assertTrue(!blocked.copy(phase = FlashSearchPhase.FOUND).suggestReverseLookup)
    }

    @Test fun unavailableDiscoveryReportsAnEngineErrorWithoutEndingTheSession() {
        val directory = Files.createTempDirectory("flash-discovery-test").toFile()
        val errors = LinkedBlockingQueue<FlashError>()
        val port = DatagramSocket(0).use { it.localPort }
        val engine = FlashEngine("Test", directory, object : FlashListener {
            override fun onError(error: FlashError) { errors.offer(error) }
        }, FlashConfig(port = 0, bindAddress = "127.0.0.1", discoveryPort = port,
            discoveryBroadcastAddresses = { emptyList() }))
        try {
            engine.start()
            engine.discover()
            assertEquals("discovery_failed", errors.poll(5, TimeUnit.SECONDS)?.code)
            assertTrue(engine.snapshot().active)
            assertEquals(FlashSearchPhase.FAILED, engine.snapshot().search?.phase)
        } finally {
            engine.stop()
            directory.delete()
        }
    }

    @Test fun noReplyIsDifferentFromAnInterfaceErrorAndNeverDiscoversSelf() {
        val directory = Files.createTempDirectory("flash-silent-search").toFile()
        val states = LinkedBlockingQueue<FlashState>()
        val errors = LinkedBlockingQueue<FlashError>()
        val port = DatagramSocket(0).use { it.localPort }
        val engine = FlashEngine("Loopback", directory, object : FlashListener {
            override fun onState(state: FlashState) { if (state.search != null) states.offer(state) }
            override fun onError(error: FlashError) { errors.offer(error) }
        }, FlashConfig(port = 0, bindAddress = "127.0.0.1", discoveryPort = port,
            discoveryBroadcastAddresses = { listOf("127.0.0.1") }))
        try {
            engine.start()
            engine.discover()
            assertEquals(FlashSearchPhase.SEARCHING, states.poll(3, TimeUnit.SECONDS)?.search?.phase)
            val done = states.poll(FLASH_QUERY_WINDOW_MS + 3_000, TimeUnit.MILLISECONDS)
            assertEquals(FlashSearchPhase.NO_REPLY, done?.search?.phase)
            assertTrue(done!!.active && done.peers.isEmpty() && errors.isEmpty())
        } finally {
            engine.stop()
            directory.delete()
        }
    }

    @Test fun localEchoDoesNotSuppressAnotherDevicesDiscovery() {
        val loopback = InetAddress.getByName("127.0.0.1")
        val port = DatagramSocket(0, loopback).use { it.localPort }
        val peer = FlashPeer(UUID.randomUUID().toString(), "Local", "127.0.0.1", 8989, System.currentTimeMillis() + 60_000)
        FlashDiscovery(port, { peer }, { _, _ -> }, { true }, broadcastAddresses = { emptyList() }).use { discovery ->
            // Reproduce both requests in order from one local socket, independent of OS broadcast routing.
            val echo = checkNotNull(discovery.discover())
            val other = UUID.randomUUID().toString()
            DatagramSocket(0, loopback).use { client ->
                client.soTimeout = 3_000
                for (query in listOf(echo, other)) {
                    val bytes = ByteArrayOutputStream().apply {
                        DataOutputStream(this).use { it.flashHeader(FLASH_DISCOVER); it.writeUTF(query) }
                    }.toByteArray()
                    client.send(DatagramPacket(bytes, bytes.size, loopback, port))
                }
                discovery.start()
                val response = DatagramPacket(ByteArray(1024), 1024)
                client.receive(response)
                val input = DataInputStream(ByteArrayInputStream(response.data, 0, response.length))
                assertEquals(FLASH_ANNOUNCE, input.flashKind())
                assertEquals(other, input.readUTF())
                assertEquals(peer.id, readFlashPeer(input, "127.0.0.1").id)
            }
        }
    }

    @Test fun blockedBroadcastDoesNotPretendThatAnIndividualDeviceFailedToReply() {
        val observed = mutableListOf<LocalNetworkIssue?>()
        val targets = listOf("192.168.1.255", "10.0.0.255")
        sendFlashDiscoveryBroadcasts({ targets }, { true },
            { throw SocketException("Permission denied: sendto") }, { observed += it })
        sendFlashDiscoveryBroadcasts({ targets }, { true },
            { if (it.startsWith("10.")) throw SocketException("Permission denied") else throw SocketException("Network is unreachable") },
            { observed += it })
        assertEquals(listOf(LocalNetworkIssue.ACCESS_DENIED, null), observed)
    }

    @Test fun discoveryDenialIsBoundToThatLookupAndRetryClearsIt() {
        val errors = LinkedBlockingQueue<FlashError>()
        val directory = Files.createTempDirectory("flash-discovery-denied").toFile()
        val port = DatagramSocket(0).use { it.localPort }
        var blocked = true
        val engine = FlashEngine("Test", directory, object : FlashListener {
            override fun onError(error: FlashError) { errors.offer(error) }
        }, FlashConfig(port = 0, bindAddress = "127.0.0.1", discoveryPort = port,
            discoveryBroadcastAddresses = {
                if (blocked) throw SocketException("Permission denied: getsockopt")
                listOf("127.0.0.1")
            }))
        try {
            engine.start()
            engine.discover()
            assertEquals("network_access_denied", errors.poll(5, TimeUnit.SECONDS)?.code)
            assertEquals(FlashSearchPhase.FAILED, engine.snapshot().search?.phase)
            assertEquals("network_access_denied", engine.snapshot().search?.failureCode)
            assertTrue(engine.snapshot().active && engine.snapshot().peers.isEmpty())
            blocked = false
            Thread.sleep(1_100)
            engine.discover()
            assertEquals(FlashSearchPhase.SEARCHING, engine.snapshot().search?.phase)
            assertEquals(null, engine.snapshot().search?.failureCode)
        } finally {
            engine.stop()
            directory.deleteRecursively()
        }
    }

    @Test fun realWindowsDenialAndAndroidErrnoRemainDistinctFromStorageAndTimeouts() {
        for (error in listOf(SocketException("Permission denied: getsockopt"),
            java.net.ConnectException("EACCES (Permission denied)"), SocketException("EPERM"),
            SocketException("Acceso denegado"))) {
            assertEquals("network_access_denied", flashFailureCode(error, discovery = true))
            assertEquals("network_access_denied", flashFailureCode(error))
        }
        assertEquals("network_unreachable", flashFailureCode(java.net.NoRouteToHostException(), discovery = true))
        assertEquals("discovery_failed", flashFailureCode(java.net.SocketTimeoutException(), discovery = true))
        assertEquals("timeout", flashFailureCode(java.net.SocketTimeoutException()))
        assertEquals("connection_failed", flashFailureCode(java.io.FileNotFoundException("Permission denied")))
        assertEquals("discovery_failed", flashFailureCode(java.net.ConnectException("Connection refused"), discovery = true))
        assertEquals("unconfirmed", flashFailureCode(FlashFailure("unconfirmed")))
    }

    @Test fun allBroadcastFailuresAreReportedOnce() {
        var failures = 0
        var attempts = 0
        sendFlashDiscoveryBroadcasts({ listOf("192.168.1.255", "10.0.0.255") }, { true }, {
            attempts++
            throw SocketException("Network is unreachable")
        }, { failures++ })
        assertEquals(2, attempts)
        assertEquals(1, failures)
    }

    @Test fun oneSuccessfulBroadcastDoesNotReportAFalseNetworkFailure() {
        var failures = 0
        val sent = mutableListOf<String>()
        sendFlashDiscoveryBroadcasts({ listOf("10.0.0.255", "192.168.1.255") }, { true }, {
            if (it.startsWith("10.")) throw SocketException("Permission denied")
            sent += it
        }, { failures++ })
        assertEquals(listOf("192.168.1.255"), sent)
        assertEquals(0, failures)
    }

    @Test fun emptyOrUnavailableInterfaceSnapshotsReportFailure() {
        var failures = 0
        val providers: List<() -> List<String>> = listOf({ emptyList() }, { throw SocketException() })
        providers.forEach { provider ->
            sendFlashDiscoveryBroadcasts(provider, { true }, { error("Must not send") }, { failures++ })
        }
        assertEquals(2, failures)
    }

    @Test fun cancellationDuringSendDoesNotEmitAnErrorOrContinueBroadcasting() {
        var active = true
        var attempts = 0
        var failures = 0
        sendFlashDiscoveryBroadcasts({ listOf("10.0.0.255", "192.168.1.255") }, { active }, {
            attempts++
            active = false
            throw SocketException("Socket closed")
        }, { failures++ })
        assertEquals(1, attempts)
        assertEquals(0, failures)
    }

    @Test fun inactiveSessionDoesNotReadInterfacesOrSend() {
        sendFlashDiscoveryBroadcasts({ error("Must not enumerate") }, { false },
            { error("Must not send") }, { error("Must not report") })
    }

    @Test fun destinationsRefreshForEachSearchAndAreDeduplicated() {
        var current = listOf("192.168.1.255", "192.168.1.255")
        val sent = mutableListOf<String>()
        repeat(2) {
            sendFlashDiscoveryBroadcasts({ current }, { true }, { sent += it }, { error("Must not fail") })
            current = listOf("172.20.0.255")
        }
        assertEquals(listOf("192.168.1.255", "172.20.0.255"), sent)
    }
}
