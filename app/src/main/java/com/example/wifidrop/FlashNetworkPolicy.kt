package com.example.wifidrop

internal data class FlashNetworkSnapshot(
    val localAddresses: List<String> = emptyList(),
    val broadcastAddresses: List<String> = emptyList(),
    val vpnActive: Boolean = false
)

/** Select destinations only; sockets keep Android's routing and VPN policy. */
internal fun selectFlashNetworkSnapshot(
    networks: List<WifiLanNetwork>, interfaces: List<WifiLanInterface>
): FlashNetworkSnapshot {
    val excluded = networks.filter { it.vpn || it.cellular }.mapNotNull { it.interfaceName }.toSet()
    val physical = networks.filter { !it.vpn && !it.cellular && (it.wifi || it.ethernet) }
        .mapNotNull { it.interfaceName }.toSet()
    val eligible = interfaces.filter {
        it.up && !it.loopback && !it.pointToPoint && it.name !in excluded &&
            // Tethering and Wi-Fi Direct may not appear in ConnectivityManager. Keep
            // broadcast-capable local interfaces without guessing an OEM interface name.
            (it.name in physical || it.broadcastAddresses.isNotEmpty())
    }
    val addresses = eligible.flatMap { it.ipv4Addresses }.filter(::isFlashLanAddress).distinct()
    val broadcasts = eligible.filter { it.ipv4Addresses.any(::isFlashLanAddress) }
        .flatMap { it.broadcastAddresses }.filter(::isFlashLanAddress).distinct()
    val vpn = networks.any { it.vpn }
    // Some Wi-Fi drivers do not expose a directed broadcast. Use the limited
    // broadcast only when a local adapter is present and there is no VPN.
    val targets = if (!vpn && broadcasts.isEmpty() && addresses.isNotEmpty()) listOf("255.255.255.255") else broadcasts
    return FlashNetworkSnapshot(addresses, targets, vpn)
}

/** Preserve the result of this lookup even when a different action changes the status line. */
internal fun flashSearchProblem(code: String?, byAddress: Boolean): Int = when (code) {
    "network_access_denied" -> R.string.flash_network_access_denied
    "network_unreachable" -> R.string.flash_network_unreachable
    "incompatible" -> R.string.flash_error_incompatible
    "busy" -> R.string.flash_error_busy
    "invalid_address" -> R.string.flash_error_invalid_address
    else -> if (byAddress) R.string.flash_address_no_reply else R.string.flash_error_discovery
}

internal fun isFlashManualAddress(value: String): Boolean =
    isFlashLanAddress(value.trim())

private fun isFlashLanAddress(value: String): Boolean {
    val parts = value.split('.')
    if (parts.size != 4) return false
    val octets = parts.map { part ->
        if (part.isEmpty() || part.length > 3 || part.any { it !in '0'..'9' }) return false
        part.toIntOrNull()?.takeIf { it in 0..255 } ?: return false
    }
    return octets[0] == 10 || (octets[0] == 172 && octets[1] in 16..31) ||
        (octets[0] == 192 && octets[1] == 168) || (octets[0] == 169 && octets[1] == 254)
}
