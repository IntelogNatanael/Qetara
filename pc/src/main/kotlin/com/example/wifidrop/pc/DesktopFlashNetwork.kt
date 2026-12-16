package com.example.wifidrop.pc

import java.net.Inet4Address
import java.net.NetworkInterface

internal data class DesktopFlashBinding(val address: String, val broadcast: String?)
internal data class DesktopFlashInterface(
    val kind: DesktopConnectionInterface,
    val pointToPoint: Boolean,
    val bindings: List<DesktopFlashBinding>
)

/** Only offer physical addresses here. The receiver can still inspect every adapter in Details. */
internal fun desktopFlashReceiveAddresses(addresses: List<String>, labels: Map<String, String>): List<String> =
    addresses.distinct().filter { address ->
        labels[address] in setOf("Wi-Fi", "Ethernet") && desktopFlashAddress(address) == address && !address.startsWith("127.")
    }.sortedBy { labels[it] != "Wi-Fi" }

/** Called on the discovery worker for each search. Never bind a socket or change the OS route. */
internal fun desktopFlashBroadcasts(): List<String> {
    val active = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().mapNotNull { adapter ->
        runCatching {
            if (!adapter.isUp || adapter.isLoopback) return@runCatching null
            val kind = desktopConnectionInterface(adapter.name, adapter.displayName, adapter.isVirtual)
            DesktopFlashInterface(kind, adapter.isPointToPoint, adapter.interfaceAddresses.mapNotNull address@{ binding ->
                val address = binding.address as? Inet4Address ?: return@address null
                DesktopFlashBinding(address.hostAddress, binding.broadcast?.hostAddress)
            })
        }.getOrNull()
    }
    return desktopFlashBroadcasts(active)
}

/** Only a usable local address can supply a broadcast. A tunnel accepting a packet
 * does not mean the announcement could be sent on the Wi-Fi network. */
internal fun desktopFlashBroadcasts(active: List<DesktopFlashInterface>): List<String> {
    fun local(value: String?) = value?.let(::desktopFlashAddress)?.takeUnless { it.startsWith("127.") }
    val broadcasts = linkedSetOf<String>()
    var tunnel = false
    var physical = false
    for (network in active) {
        if (network.pointToPoint || network.kind.label == "VPN") {
            tunnel = true
            continue
        }
        if (network.kind.priority == 3) continue // Virtual adapter.
        for (binding in network.bindings) {
            val address = local(binding.address) ?: continue
            if (network.kind.priority in 0..1) physical = true
            val target = local(binding.broadcast) ?: continue
            if (target != address) broadcasts += target
        }
    }
    // Some physical drivers omit their broadcast. Do not use the global fallback with a VPN.
    return if (broadcasts.isEmpty() && physical && !tunnel) listOf("255.255.255.255") else broadcasts.toList()
}
