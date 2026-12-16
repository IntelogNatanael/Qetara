package com.example.wifidrop.protocol.flash

import java.net.SocketException
import java.net.DatagramSocket
import java.nio.file.Files
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FlashDiscoveryTest {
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
        } finally {
            engine.stop()
            directory.delete()
        }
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
