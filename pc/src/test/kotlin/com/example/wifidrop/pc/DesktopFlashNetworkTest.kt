package com.example.wifidrop.pc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopFlashNetworkTest {
    private fun adapter(
        name: String, ip: String, broadcast: String?, pointToPoint: Boolean = false, virtual: Boolean = false
    ) = DesktopFlashInterface(desktopConnectionInterface(name, name, virtual), pointToPoint,
        listOf(DesktopFlashBinding(ip, broadcast)))

    private val wifi = adapter("Wi-Fi", "192.168.10.4", "192.168.10.255")
    private val vpn = adapter("Ethernet WireGuard", "10.90.1.2", "10.90.1.255")
    private val vm = adapter("vEthernet (WSL)", "172.25.1.10", "172.25.1.255")
    private val ppp = adapter("en5", "172.17.0.2", "172.17.0.255", pointToPoint = true)

    @Test fun wifiAndEthernetSurviveVpnWithoutUsingAHostWideBroadcast() {
        val ethernet = adapter("Ethernet", "10.5.2.1", "10.5.2.255")
        assertEquals(listOf("192.168.10.255", "10.5.2.255"),
            desktopFlashBroadcasts(listOf(vpn, vm, wifi, ethernet, ppp, wifi)))
        assertEquals(listOf("192.168.10.255"), desktopFlashBroadcasts(listOf(wifi)))
    }

    @Test fun noAutomaticAnnouncementsThroughKnownTunnelsOrVirtualAdapters() {
        val virtual = adapter("Ethernet", "10.9.0.1", "10.9.0.255", virtual = true)
        val tun = adapter("tun1", "10.10.1.5", "10.10.1.255")
        assertTrue(desktopFlashBroadcasts(listOf(vpn, vm, virtual, tun, ppp)).isEmpty())
        assertTrue(desktopFlashBroadcasts(emptyList()).isEmpty())
        // The user can still explicitly try the peer's private IP, subject to system routing.
        assertEquals(FlashManualTarget("10.90.1.4", 8989),
            desktopFlashManualTarget("10.90.1.4", "8989", listOf("10.90.1.2")))
    }

    @Test fun fallbackNeedsAPhysicalLocalAddressAndNoTunnel() {
        val noBroadcast = adapter("Wi-Fi", "192.168.10.1", null)
        assertEquals(listOf("255.255.255.255"), desktopFlashBroadcasts(listOf(noBroadcast)))
        assertTrue(desktopFlashBroadcasts(listOf(noBroadcast, vpn.copy(bindings = emptyList()))).isEmpty())
        assertTrue(desktopFlashBroadcasts(listOf(noBroadcast, ppp)).isEmpty())
        assertTrue(desktopFlashBroadcasts(listOf(adapter("en0", "10.1.1.2", null))).isEmpty())
    }

    @Test fun unrecognizedNamesCanUseLocalBroadcastsButBindingsStayPaired() {
        val mixed = wifi.copy(bindings = listOf(
            DesktopFlashBinding("192.0.2.1", "10.5.2.255"),
            DesktopFlashBinding("10.1.2.3", "192.0.2.255"),
            DesktopFlashBinding("10.1.2.3", "10.1.2.3"),
            DesktopFlashBinding("127.0.0.1", "127.255.255.255"),
            DesktopFlashBinding("10.4.0.2", "10.4.255.255")
        ))
        val unknown = adapter("en0", "169.254.0.4", "169.254.255.255")
        assertEquals(listOf("10.4.255.255", "169.254.255.255"),
            desktopFlashBroadcasts(listOf(mixed, unknown)))
    }
}
