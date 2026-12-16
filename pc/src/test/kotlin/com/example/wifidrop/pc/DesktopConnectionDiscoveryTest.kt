package com.example.wifidrop.pc

import kotlin.test.*

class DesktopConnectionDiscoveryTest {
    private fun peer(id: String, ip: String, seen: Long = 1000L) =
        DesktopLanPeer(id, id, ip, sessionActive = true, trustedByHost = true, globalLanJoined = true, lastSeenAtMs = seen)

    @Test
    fun manualRefreshCanNoticeLossOfTheLocalNetworkBeforeTheTimer() {
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.1.10", 0)
        val vpn = LocalNetworkEndpoint("VPN", "10.2.0.2", 2)
        val available = peer("one", "192.168.1.7")
        val peers = mutableListOf(available)
        assertFalse(desktopInvalidateDepartedNetwork(listOf(wifi), listOf(vpn, wifi), peers))
        assertEquals(available, peers.single())
        assertTrue(desktopInvalidateDepartedNetwork(listOf(vpn, wifi), listOf(vpn), peers))
        assertEquals(available.copy(sessionActive = false, globalLanJoined = false), peers.single())
        assertNotNull(desktopDestinationIssue(available.ip, available, peers))
        assertFalse(desktopInvalidateDepartedNetwork(listOf(vpn), listOf(vpn), peers))
    }

    @Test
    fun aDepartingAdapterRevokesSearchResultsButAddingAVpnDoesNot() {
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.1.10", 0)
        val ethernet = LocalNetworkEndpoint("Ethernet", "172.16.0.10", 1)
        val vpn = LocalNetworkEndpoint("VPN", "10.2.0.2", 2)
        assertTrue(desktopScanStillLocal(listOf(wifi), listOf(vpn, wifi)))
        assertTrue(desktopScanStillLocal(listOf(vpn, wifi), listOf(wifi)))
        assertFalse(desktopScanStillLocal(listOf(wifi), listOf(vpn)))
        assertFalse(desktopScanStillLocal(listOf(vpn), listOf(wifi, vpn)))
        assertTrue(desktopScanStillLocal(emptyList(), listOf(vpn)))
        assertFalse(desktopScanStillLocal(listOf(wifi, ethernet), listOf(ethernet)))
        assertFalse(desktopScanStillLocal(listOf(wifi), listOf(wifi.copy(address = "192.168.3.10"))))
    }

    @Test
    fun changingPortRevokesResultsWithoutStartingAnotherWorker() {
        val discovery = DesktopConnectionDiscovery()
        val previous = assertNotNull(discovery.begin(8988))
        discovery.invalidate()
        assertTrue(discovery.busy)
        assertNull(discovery.begin(8990))
        assertEquals(DesktopConnectionDiscoveryCompletion.STALE, discovery.complete(previous, 8990))
        assertFalse(discovery.busy)
        assertNotNull(discovery.begin(8990))
    }

    @Test
    fun returningToOriginalPortDoesNotRestoreOldResults() {
        val discovery = DesktopConnectionDiscovery()
        val previous = assertNotNull(discovery.begin(8988))
        discovery.invalidate()
        discovery.invalidate()
        assertEquals(DesktopConnectionDiscoveryCompletion.STALE, discovery.complete(previous, 8988))
    }

    @Test
    fun portMismatchOrInvalidPortCannotPublish() {
        for (currentPort in listOf(8990, null)) {
            val discovery = DesktopConnectionDiscovery()
            val previous = assertNotNull(discovery.begin(8988))
            assertEquals(DesktopConnectionDiscoveryCompletion.STALE, discovery.complete(previous, currentPort))
            assertFalse(discovery.busy)
        }
    }

    @Test
    fun lateCompletionCannotReleaseNewWorker() {
        val discovery = DesktopConnectionDiscovery()
        val first = assertNotNull(discovery.begin(8988))
        assertEquals(DesktopConnectionDiscoveryCompletion.CURRENT, discovery.complete(first, 8988))
        val second = assertNotNull(discovery.begin(8988))
        assertEquals(DesktopConnectionDiscoveryCompletion.IGNORE, discovery.complete(first, 8988))
        assertTrue(discovery.busy)
        assertNull(discovery.begin(8988))
        assertEquals(DesktopConnectionDiscoveryCompletion.CURRENT, discovery.complete(second, 8988))
    }

    @Test
    fun closingRevokesPublicationAndFutureSearches() {
        val discovery = DesktopConnectionDiscovery()
        val request = assertNotNull(discovery.begin(8988))
        discovery.close()
        assertNull(discovery.begin(8988))
        assertEquals(DesktopConnectionDiscoveryCompletion.IGNORE, discovery.complete(request, 8988))
        assertNull(discovery.begin(8988))
    }

    @Test
    fun completeSearchMarksCoveredAbsentPeersUnavailable() {
        val previous = peer("phone", "192.168.1.2")
        val scan = DesktopConnectionScanResult(emptyList(), setOf(previous.ip), complete = true)
        val reconciled = desktopConnectionReconcilePeers(listOf(previous), scan, 2000L, 3000L)
        assertEquals(previous.copy(sessionActive = false, globalLanJoined = false), reconciled.retained.single())
        assertTrue(reconciled.discovered.isEmpty())
    }

    @Test
    fun partialSearchDoesNotClaimAbsentPeersAreUnavailable() {
        val previous = peer("phone", "192.168.1.2")
        val scan = DesktopConnectionScanResult(emptyList(), setOf(previous.ip), complete = false)
        assertEquals(listOf(previous), desktopConnectionReconcilePeers(listOf(previous), scan, 2000L, 3000L).retained)
    }

    @Test
    fun successfulConnectionByVpnAddressOutsideSearchIsPreserved() {
        val vpnPeer = peer("manual-vpn-phone", "100.100.20.5")
        val scan = DesktopConnectionScanResult(emptyList(), setOf("192.168.1.2"), complete = true)
        assertEquals(listOf(vpnPeer), desktopConnectionReconcilePeers(listOf(vpnPeer), scan, 200_000L, 201_000L).retained)
        val withoutLocalSubnet = scan.copy(attemptedAddresses = emptySet())
        assertEquals(listOf(vpnPeer), desktopConnectionReconcilePeers(listOf(vpnPeer), withoutLocalSubnet, 200_000L, 201_000L).retained)
    }

    @Test
    fun messageObservedDuringSearchKeepsPeerAvailable() {
        val incoming = peer("phone", "192.168.1.2", seen = 2500L)
        val scan = DesktopConnectionScanResult(emptyList(), setOf(incoming.ip), complete = true)
        assertEquals(listOf(incoming), desktopConnectionReconcilePeers(listOf(incoming), scan, 2000L, 3000L).retained)
    }

    @Test
    fun olderScanObservationCannotReplaceNewIdentityAtReusedAddress() {
        val incoming = peer("new-phone", "192.168.1.2", seen = 2500L)
        val earlier = peer("old-phone", incoming.ip, seen = 2100L)
        val scan = DesktopConnectionScanResult(listOf(earlier), setOf(incoming.ip), complete = true)
        val reconciled = desktopConnectionReconcilePeers(listOf(incoming), scan, 2000L, 3000L)
        assertEquals(listOf(incoming), reconciled.retained)
        assertTrue(reconciled.discovered.isEmpty())
    }

    @Test
    fun staleCoveredPeerExpiresButNewDiscoveryIsMergedByCaller() {
        val previous = peer("phone", "192.168.1.2")
        val detected = peer("new-phone", "192.168.1.3", seen = 201_000L)
        val scan = DesktopConnectionScanResult(listOf(detected), setOf(previous.ip, detected.ip), complete = true)
        val reconciled = desktopConnectionReconcilePeers(listOf(previous), scan, 200_000L, 201_000L)
        assertTrue(reconciled.retained.isEmpty())
        assertEquals(listOf(detected), reconciled.discovered)
    }
}
