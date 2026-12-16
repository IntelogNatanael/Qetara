package com.example.wifidrop

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {

    fun currentWifiLanSnapshot(
        context: Context,
        wifiHotspotInterfaceNames: Set<String> = emptySet(),
        excludedInterfaceNames: Set<String> = emptySet()
    ): WifiLanSnapshot {
        return selectWifiLanSnapshot(readNetworks(context), readInterfaces(wifiHotspotInterfaceNames), wifiHotspotInterfaceNames, excludedInterfaceNames)
    }

    internal fun currentFlashNetworkSnapshot(context: Context): FlashNetworkSnapshot =
        selectFlashNetworkSnapshot(readNetworks(context), readInterfaces())

    private fun readNetworks(context: Context): List<WifiLanNetwork> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return emptyList()
        val active = runCatching { cm.activeNetwork }.getOrNull()
        return runCatching {
            // This presenter already refreshes snapshots. Include non-default Wi-Fi when
            // Android selects cellular/VPN as its Internet network; do not require Internet.
            @Suppress("DEPRECATION")
            val available = runCatching { cm.allNetworks.toList() }.getOrDefault(emptyList())
            (listOfNotNull(active) + available).distinct().mapNotNull { network ->
                val capabilities = runCatching { cm.getNetworkCapabilities(network) }.getOrNull() ?: return@mapNotNull null
                // One disappearing network must not discard the remaining physical LAN.
                val link = runCatching { cm.getLinkProperties(network) }.getOrNull()
                WifiLanNetwork(
                    interfaceName = link?.interfaceName,
                    ipv4Addresses = link?.linkAddresses.orEmpty()
                        .mapNotNull { (it.address as? Inet4Address)?.hostAddress },
                    wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                    vpn = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                    cellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                    isDefault = network == active,
                    ethernet = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readInterfaces(names: Set<String>? = null): List<WifiLanInterface> {
        val candidates = if (names == null) runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        }.getOrDefault(emptyList()) else names.mapNotNull { name ->
            runCatching { NetworkInterface.getByName(name) }.getOrNull()
        }
        return candidates.mapNotNull { network ->
            runCatching {
                WifiLanInterface(
                    name = network.name,
                    ipv4Addresses = network.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress },
                    up = network.isUp,
                    loopback = network.isLoopback,
                    pointToPoint = network.isPointToPoint,
                    broadcastAddresses = runCatching {
                        network.interfaceAddresses.mapNotNull { it.broadcast?.hostAddress }
                    }.getOrDefault(emptyList())
                )
            }.getOrNull()
        }
    }

    fun subnetCandidates(localIpv4: String): List<String> {
        val trimmed = localIpv4.trim()
        val prefix = trimmed.substringBeforeLast(".", "")
        val own = trimmed.substringAfterLast(".", "").toIntOrNull()
        if (prefix.isBlank()) return emptyList()

        return (1..254)
            .asSequence()
            .filter { own == null || it != own }
            .map { "$prefix.$it" }
            .toList()
    }
}
