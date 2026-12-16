package com.example.wifidrop.pc

import kotlin.test.*

class DesktopConnectionNetworkTest {
    @get:org.junit.Rule val language = desktopTestLanguage("es-PE")

    @Test
    fun physicalWifiAndEthernetPrecedeExplicitVpn() {
        assertEquals(DesktopConnectionInterface("Wi-Fi", 0), desktopConnectionInterface("wlan0", "Intel Wi-Fi", false))
        assertEquals(DesktopConnectionInterface("Ethernet", 1), desktopConnectionInterface("eth0", "Ethernet", false))
        assertEquals(DesktopConnectionInterface("VPN", 2), desktopConnectionInterface("tun0", "WireGuard", false))
    }

    @Test
    fun explicitTunnelAndVirtualNamesOverridePhysicalLookingNames() {
        assertEquals("VPN", desktopConnectionInterface("wlan0", "VPN Wi-Fi", false).label)
        assertEquals("VPN", desktopConnectionInterface("eth0", "Tailscale Ethernet", true).label)
        assertEquals(3, desktopConnectionInterface("wlan0", "Wi-Fi", true).priority)
        assertEquals(3, desktopConnectionInterface("eth0", "vEthernet (WSL)", false).priority)
        assertEquals(3, desktopConnectionInterface("wlan0", "Microsoft Wi-Fi Direct Virtual Adapter", false).priority)
    }

    @Test
    fun unknownAdapterDoesNotGainAutomaticScanPriority() {
        assertEquals(4, desktopConnectionInterface("tun0", "Private tunnel", false).priority)
        assertEquals(4, desktopConnectionInterface("unknown0", null, false).priority)
    }

    @Test
    fun tunnelHintsOverridePhysicalNamesWithoutAddingScanTargets() {
        assertEquals(DesktopConnectionInterface("VPN", 4), desktopConnectionInterface("tun0", "Ethernet", false))
        assertEquals(DesktopConnectionInterface("VPN", 4), desktopConnectionInterface("wlan0", "Wintun Wi-Fi", false))
        assertEquals(DesktopConnectionInterface("VPN", 4), desktopConnectionInterface("ppp0", null, false))
    }

    @Test
    fun localDiscoveryIgnoresVpnEvenWhenItLooksLikeEthernet() {
        val vpn = desktopConnectionInterface("eth4", "ProtonVPN Tunnel", false)
        val generic = desktopConnectionInterface("eth5", "Generic Ethernet", false, pointToPoint = true)
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.20.4", 0)
        val ethernet = LocalNetworkEndpoint("Ethernet", "192.168.10.3", 1)
        val tunnels = listOf(
            LocalNetworkEndpoint(vpn.label, "10.2.0.2", vpn.priority),
            LocalNetworkEndpoint(generic.label, "10.6.0.1", generic.priority)
        )
        assertEquals(listOf(wifi, ethernet), desktopDiscoveryEndpoints(tunnels + wifi + ethernet))
        assertTrue(desktopDiscoveryEndpoints(tunnels).isEmpty())
        assertTrue(desktopDiscoveryUnavailable(tunnels).contains("VPN"))
        assertTrue(desktopDiscoveryUnavailable(tunnels).contains("IP"))
        assertEquals(tunnels, desktopSessionAddressChoices(tunnels))
    }

    @Test
    fun fallbackCannotTurnATunnelOrVirtualInterfaceIntoTheOnlyLocalNetwork() {
        val unknown = LocalNetworkEndpoint("en0", "192.168.0.2", 4)
        val virtual = LocalNetworkEndpoint("Virtual", "172.18.0.1", 3)
        val tunnel = LocalNetworkEndpoint("VPN", "10.2.0.2", 4)
        assertTrue(desktopDiscoveryEndpoints(listOf(virtual)).isEmpty())
        assertTrue(desktopDiscoveryEndpoints(listOf(tunnel)).isEmpty())
        assertTrue(desktopDiscoveryEndpoints(listOf(unknown, tunnel)).isEmpty())
        assertEquals(listOf(unknown), desktopDiscoveryEndpoints(listOf(unknown)))
        assertTrue(desktopDiscoveryEndpoints(emptyList()).isEmpty())
        assertFalse(desktopDiscoveryUnavailable(emptyList()).contains("VPN"))
    }

    @Test
    fun sharingPrefersPhysicalAddressesRegardlessOfEnumerationOrder() {
        val vpn = LocalNetworkEndpoint("VPN", "10.0.0.2", 2)
        val ethernet = LocalNetworkEndpoint("Ethernet", "192.168.10.3", 1)
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.20.4", 0)
        assertEquals(ethernet, desktopConnectionPrimaryEndpoint(listOf(vpn, ethernet)))
        assertEquals(wifi, desktopConnectionPrimaryEndpoint(listOf(vpn, ethernet, wifi)))
        assertNull(desktopConnectionPrimaryEndpoint(listOf(vpn, LocalNetworkEndpoint("Virtual", "172.18.0.1", 3))))
        assertNull(desktopConnectionPrimaryEndpoint(emptyList()))
    }

    @Test
    fun onlyAnExplicitChoiceCanIncludeTheVpnWhenSharing() {
        val tunnel = LocalNetworkEndpoint("VPN", "10.0.0.2", 4)
        val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.10.2", 0)
        val ethernet = LocalNetworkEndpoint("Ethernet", "192.168.11.2", 1)
        val virtual = LocalNetworkEndpoint("Virtual", "172.18.0.1", 3)
        val choices = desktopSessionAddressChoices(listOf(tunnel, virtual, ethernet, wifi, wifi, tunnel))
        assertEquals(listOf(wifi, ethernet, tunnel), choices)
        assertEquals(wifi, desktopConnectionPrimaryEndpoint(choices))
        assertNull(desktopConnectionPrimaryEndpoint(desktopSessionAddressChoices(listOf(tunnel, virtual))))
        assertTrue(desktopSessionAddressChoices(listOf(virtual)).isEmpty())
    }

    @Test
    fun copyingSessionWithoutSafeDefaultNeverCopiesAnEmptyAddress() {
        assertEquals("Qetara\nPuerto: 8988\nCódigo: QETARA24\nPIN: 123456",
            desktopConnectionSessionDetails(null, "8988", "QETARA24", "123456"))
        assertEquals("Qetara\nIP: 192.168.1.2\nPuerto: 8988\nCódigo: QETARA24\nPIN: 123456",
            desktopConnectionSessionDetails("192.168.1.2", "8988", "QETARA24", "123456"))
    }
}
