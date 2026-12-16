package com.example.wifidrop.pc

internal data class DesktopConnectionInterface(val label: String, val priority: Int)

/** Names are hints for display, not evidence that an address can reach the other device. */
internal fun desktopConnectionInterface(
    name: String, displayName: String?, virtual: Boolean, pointToPoint: Boolean = false
): DesktopConnectionInterface {
    val label = "$name ${displayName.orEmpty()}".lowercase()
    return when {
        "vpn" in label || "wireguard" in label || "tailscale" in label || "zerotier" in label ->
            DesktopConnectionInterface("VPN", 2)
        pointToPoint || "wintun" in label || "tunnel" in label || Regex("\\b(?:tun|tap|utun|ppp)\\d*\\b").containsMatchIn(label) ->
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

/** Restrict automatic local discovery independently of the addresses a user may enter or copy.
 * Preserve the existing single-adapter fallback on systems that only expose an unlabelled NIC.
 */
internal fun desktopDiscoveryEndpoints(endpoints: List<LocalNetworkEndpoint>): List<LocalNetworkEndpoint> {
    val physical = endpoints.filter { it.priority in 0..1 }
    if (physical.isNotEmpty()) return physical
    if (endpoints.any { it.label == "VPN" || it.priority == 3 }) return emptyList()
    return endpoints.take(1)
}

internal fun desktopDiscoveryUnavailable(endpoints: List<LocalNetworkEndpoint>): String = when {
    endpoints.any { it.label == "VPN" } -> desktopCopy(
        "No se detectó una red local para buscar. Comprueba el acceso a la red local en la VPN o escribe la IP del otro equipo.",
        "No local network detected for discovery. Check local network access in your VPN or enter the other device’s IP."
    )
    else -> desktopCopy(
        "No se detectó una IP local para buscar. Puedes conectar escribiendo la IP del receptor.",
        "No local IP available for discovery. You can enter the receiving device’s IP."
    )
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
    val known = desktopDiscoveryEndpoints(previous).map { it.address }
    return known.isNotEmpty() && desktopDiscoveryEndpoints(latest).none { it.address in known }
}

/** A manual refresh may see the switch before the periodic address observer does.
 * Retain conversations and drafts, but require fresh evidence of availability.
 */
internal fun desktopInvalidateDepartedNetwork(
    previous: List<LocalNetworkEndpoint>,
    latest: List<LocalNetworkEndpoint>,
    peers: MutableList<DesktopLanPeer>
): Boolean {
    if (!desktopLocalNetworkChanged(previous, latest)) return false
    for (i in peers.indices) peers[i] = peers[i].copy(sessionActive = false, globalLanJoined = false)
    return true
}

/** Discard a search if one of its local addresses went away during the search. */
internal fun desktopScanStillLocal(before: List<LocalNetworkEndpoint>, after: List<LocalNetworkEndpoint>): Boolean {
    val searched = desktopDiscoveryEndpoints(before)
    val remaining = desktopDiscoveryEndpoints(after).map { it.address }.toSet()
    if (searched.isEmpty()) return remaining.isEmpty()
    return searched.all { it.address in remaining }
}

internal fun desktopConnectionSessionDetails(address: String?, port: String, token: String, pin: String): String =
    buildString {
        append("Qetara\n")
        if (!address.isNullOrBlank()) append("IP: $address\n")
        append(desktopCopy("Puerto: $port\nCódigo: $token\nPIN: $pin", "Port: $port\nCode: $token\nPIN: $pin"))
    }
