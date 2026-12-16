package com.example.wifidrop.pc

internal data class DesktopConnectionInterface(val label: String, val priority: Int)

/** Names are hints for display, not evidence that an address can reach the other device. */
internal fun desktopConnectionInterface(name: String, displayName: String?, virtual: Boolean): DesktopConnectionInterface {
    val label = "$name ${displayName.orEmpty()}".lowercase()
    return when {
        "vpn" in label || "wireguard" in label || "tailscale" in label || "zerotier" in label ->
            DesktopConnectionInterface("VPN", 2)
        // These names were not admitted as VPN scan targets. Keep them out of the
        // automatic scan group while preventing a misleading physical default.
        "wintun" in label || "tunnel" in label || Regex("\\b(?:tun|tap|utun|ppp)\\d*\\b").containsMatchIn(label) ->
            DesktopConnectionInterface("VPN", 4)
        virtual || Regex("\\bvirtual\\b").containsMatchIn(label) ||
            listOf("vethernet", "hyper-v", "wsl", "virtualbox", "vmware", "docker").any { it in label } ->
            DesktopConnectionInterface("Virtual", 3)
        "wi-fi" in label || "wifi" in label || "wlan" in label -> DesktopConnectionInterface("Wi-Fi", 0)
        "ethernet" in label || Regex("\\beth\\d*\\b").containsMatchIn(label) || "lan" in label ->
            DesktopConnectionInterface("Ethernet", 1)
        else -> DesktopConnectionInterface(displayName?.trim()?.take(28)?.ifBlank { null } ?: name.take(28), 4)
    }
}

/** A tunnel or virtual adapter is never silently selected for sharing connection details. */
internal fun desktopConnectionPrimaryEndpoint(endpoints: List<LocalNetworkEndpoint>): LocalNetworkEndpoint? =
    endpoints.filter { it.priority in 0..1 }
        .minWithOrNull(compareBy<LocalNetworkEndpoint> { it.priority }.thenBy { it.label }.thenBy { it.address })

/** Only explicitly chosen VPN addresses may be copied. Unknown and virtual adapters stay in Settings. */
internal fun desktopSessionAddressChoices(endpoints: List<LocalNetworkEndpoint>): List<LocalNetworkEndpoint> =
    endpoints.filter { it.priority in 0..1 || it.label == "VPN" }
        .sortedWith(compareBy<LocalNetworkEndpoint> { it.priority }.thenBy { it.label }.thenBy { it.address })
        .distinctBy { it.address }

/** VPN appearance on its own is not a physical network change. */
internal fun desktopLocalNetworkChanged(previous: List<LocalNetworkEndpoint>, latest: List<LocalNetworkEndpoint>): Boolean {
    val known = previous.filter { it.priority in 0..1 }.map { it.address }
    return known.isNotEmpty() && latest.none { it.priority in 0..1 && it.address in known }
}

internal fun desktopConnectionSessionDetails(address: String?, port: String, token: String, pin: String): String =
    buildString {
        append("Qetara\n")
        if (!address.isNullOrBlank()) append("IP: $address\n")
        append(desktopCopy("Puerto: $port\nCódigo: $token\nPIN: $pin", "Port: $port\nCode: $token\nPIN: $pin"))
    }
