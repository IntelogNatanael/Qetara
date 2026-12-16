package com.example.wifidrop.presentation

import com.example.wifidrop.KnownPeerSnapshot
import com.example.wifidrop.WifiLanSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanScanResultTest {
    private val network = WifiLanSnapshot(connected = true, ipv4 = "192.168.1.2", vpnActive = true)
    private val addresses = listOf("192.168.1.3", "192.168.1.4")
    private val device = KnownPeerSnapshot("id", "PC", addresses.last(), true, true, 80L)

    @Test fun marksOnlyCheckedAddressesWithoutRepliesAndRespectsNewerContact() {
        val scan = checkNotNull(completedLanScan(100L, network, network, addresses, listOf(addresses.first())))
        assertEquals(setOf(addresses.last()), scan.stillUnanswered(listOf(device)))
        assertEquals(emptySet<String>(), scan.stillUnanswered(listOf(device.copy(lastSeenAtMs = 101L))))
        val retry = checkNotNull(completedLanScan(200L, network, network, addresses, addresses))
        assertEquals(emptySet<String>(), retry.stillUnanswered(listOf(device)))
    }

    @Test fun incrementalRepliesStayOnTheNetworkThatStartedTheSearch() {
        assertEquals(true, network.matchesScan(network))
        assertEquals(false, network.copy(vpnActive = false).matchesScan(network))
        assertEquals(false, network.copy(ipv4 = "192.168.2.2").matchesScan(network))
        val offline = WifiLanSnapshot(connected = false, ipv4 = null)
        assertEquals(false, offline.matchesScan(offline))
    }

    @Test fun aNetworkChangeOrAnUnavailableRangeCannotMarkSavedDevicesAbsent() {
        listOf(network.copy(connected = false), network.copy(ipv4 = null),
            network.copy(ipv4 = "192.168.1.8"), network.copy(vpnActive = false)).forEach { changed ->
            assertNull(completedLanScan(100L, network, changed, addresses, emptyList()))
        }
        assertNull(completedLanScan(100L, network, network, emptyList(), emptyList()))
    }
}
