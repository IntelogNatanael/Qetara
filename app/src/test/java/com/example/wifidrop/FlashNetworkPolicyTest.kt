package com.example.wifidrop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashNetworkPolicyTest {
    private val wifi = WifiLanNetwork("wlan0", listOf("192.168.4.20"), wifi = true)
    private val lan = WifiLanInterface("wlan0", wifi.ipv4Addresses, broadcastAddresses = listOf("192.168.4.255"))

    @Test fun vpnWithUnderlyingWifiDoesNotSupplyTheLanAddressOrBroadcast() {
        val vpn = WifiLanNetwork("vendor_vpn", listOf("10.8.0.2"), wifi = true, vpn = true, isDefault = true)
        val tunnel = WifiLanInterface("vendor_vpn", vpn.ipv4Addresses, broadcastAddresses = listOf("10.8.0.255"))
        val snapshot = selectFlashNetworkSnapshot(listOf(vpn, wifi), listOf(tunnel, lan))
        assertEquals(listOf("192.168.4.20"), snapshot.localAddresses)
        assertEquals(listOf("192.168.4.255"), snapshot.broadcastAddresses)
        assertTrue(snapshot.vpnActive)
    }

    @Test fun vpnDetectionDoesNotDependOnLinkPropertiesOrWifi() {
        val vpn = WifiLanNetwork(null, emptyList(), wifi = false, vpn = true)
        assertTrue(selectFlashNetworkSnapshot(listOf(vpn), emptyList()).vpnActive)
        assertFalse(selectFlashNetworkSnapshot(emptyList(), emptyList()).vpnActive)
    }

    @Test fun missingDirectedBroadcastFallsBackOnlyOnAnAvailableLanWithoutVpn() {
        val noBroadcast = listOf(lan.copy(broadcastAddresses = emptyList()))
        val vpn = WifiLanNetwork("tun0", emptyList(), wifi = true, vpn = true)
        assertEquals(listOf("255.255.255.255"), selectFlashNetworkSnapshot(listOf(wifi), noBroadcast).broadcastAddresses)
        assertTrue(selectFlashNetworkSnapshot(listOf(wifi, vpn), noBroadcast).broadcastAddresses.isEmpty())
        assertTrue(selectFlashNetworkSnapshot(emptyList(), noBroadcast).broadcastAddresses.isEmpty())
    }

    @Test fun cellularPrivateAddressIsNotAdvertisedAsLan() {
        val cell = WifiLanNetwork("modem0", listOf("10.2.3.4"), wifi = false, cellular = true)
        val adapter = WifiLanInterface("modem0", cell.ipv4Addresses, broadcastAddresses = listOf("10.2.3.255"))
        assertEquals(FlashNetworkSnapshot(), selectFlashNetworkSnapshot(listOf(cell), listOf(adapter)))
    }

    @Test fun tetheringAndDirectInterfacesKeepWorkingWithoutAnInternetNetwork() {
        listOf("vendor_ap7", "p2p-wlan0-0", "rndis0").forEach { name ->
            val local = lan.copy(name = name)
            assertEquals(listOf("192.168.4.20"), selectFlashNetworkSnapshot(emptyList(), listOf(local)).localAddresses)
            assertEquals(listOf("192.168.4.255"), selectFlashNetworkSnapshot(emptyList(), listOf(local)).broadcastAddresses)
        }
    }

    @Test fun ethernetIsAvailableWithoutWifiOrInternetValidation() {
        val ethernet = wifi.copy(interfaceName = "eth0", wifi = false, ethernet = true)
        val snapshot = selectFlashNetworkSnapshot(listOf(ethernet), listOf(lan.copy(name = "eth0")))
        assertEquals(listOf("192.168.4.20"), snapshot.localAddresses)
    }

    @Test fun pointToPointLoopbackAndDownAdaptersAreExcludedEvenWhenMetadataIsStale() {
        listOf(lan.copy(pointToPoint = true), lan.copy(loopback = true), lan.copy(up = false)).forEach {
            assertEquals(FlashNetworkSnapshot(), selectFlashNetworkSnapshot(listOf(wifi), listOf(it)))
        }
    }

    @Test fun anUnreportedPointToPointTunnelCannotSupplyALanAddress() {
        val tunnel = lan.copy(name = "tun0", pointToPoint = true)
        assertEquals(FlashNetworkSnapshot(), selectFlashNetworkSnapshot(emptyList(), listOf(tunnel)))
    }

    @Test fun onlyProtocolSupportedLocalIpv4AddressesAreShown() {
        val invalid = listOf("127.0.0.1", "0.0.0.0", "255.255.255.255", "224.0.0.1", "8.8.8.8", "10.2.3.256", "192.168.1", "qetara.local", "::1")
        val snapshot = selectFlashNetworkSnapshot(listOf(wifi), listOf(lan.copy(ipv4Addresses = invalid + "169.254.2.3")))
        assertEquals(listOf("169.254.2.3"), snapshot.localAddresses)
    }

    @Test fun disconnectedOrReplacedInterfacesDoNotRetainOldAddresses() {
        assertEquals(FlashNetworkSnapshot(), selectFlashNetworkSnapshot(listOf(wifi), emptyList()))
        val changed = lan.copy(ipv4Addresses = listOf("172.20.1.7"), broadcastAddresses = listOf("172.20.1.255"))
        assertEquals(FlashNetworkSnapshot(listOf("172.20.1.7"), listOf("172.20.1.255")),
            selectFlashNetworkSnapshot(listOf(wifi), listOf(changed)))
    }

    @Test fun duplicateInterfaceAddressesDoNotCauseDuplicateBroadcasts() {
        assertEquals(FlashNetworkSnapshot(lan.ipv4Addresses, lan.broadcastAddresses),
            selectFlashNetworkSnapshot(listOf(wifi), listOf(lan, lan)))
    }
}
