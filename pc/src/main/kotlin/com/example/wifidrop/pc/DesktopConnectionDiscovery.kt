package com.example.wifidrop.pc

internal data class DesktopConnectionDiscoveryRequest(val generation: Int, val port: Int, val startedAtMs: Long)

internal data class DesktopConnectionScanResult(
    val peers: List<DesktopLanPeer>,
    val attemptedAddresses: Set<String>,
    val complete: Boolean
)

internal data class DesktopConnectionPeerReconciliation(
    val retained: List<DesktopLanPeer>,
    val discovered: List<DesktopLanPeer>
)

/** An incomplete search, or a search of another subnet, cannot establish absence. */
internal fun desktopConnectionReconcilePeers(
    current: List<DesktopLanPeer>,
    scan: DesktopConnectionScanResult,
    startedAtMs: Long,
    nowMs: Long = System.currentTimeMillis()
): DesktopConnectionPeerReconciliation {
    val retained = current.mapNotNull { peer ->
        val observed = scan.peers.any { it.ip == peer.ip || it.id == peer.id }
        when {
            !scan.complete || peer.ip !in scan.attemptedAddresses || peer.lastSeenAtMs > startedAtMs || observed -> peer
            peer.lastSeenAtMs < nowMs - 120_000L -> null
            else -> peer.copy(sessionActive = false, globalLanJoined = false)
        }
    }
    val discovered = scan.peers.filter { found ->
        current.none { (it.id == found.id || it.ip == found.ip) && it.lastSeenAtMs > found.lastSeenAtMs }
    }
    return DesktopConnectionPeerReconciliation(retained, discovered)
}

/** Called on the stop worker, never on the UI thread. A timeout changes copy, not readiness. */
internal fun awaitDesktopReceiverStop(listener: Thread?, feedbackAfterMs: Long = 1_500, onSlow: () -> Unit) {
    if (listener == null) return
    listener.join(feedbackAfterMs)
    if (listener.isAlive) {
        onSlow()
        listener.join()
    }
}

internal enum class DesktopConnectionDiscoveryCompletion { CURRENT, STALE, IGNORE }

/** Used on the UI thread: invalidation revokes publication, not the active worker's slot. */
internal class DesktopConnectionDiscovery {
    private var generation = 0
    private var active: DesktopConnectionDiscoveryRequest? = null
    private var closed = false

    val busy: Boolean get() = active != null

    fun begin(port: Int, nowMs: Long = System.currentTimeMillis()): DesktopConnectionDiscoveryRequest? {
        if (closed || busy) return null
        return DesktopConnectionDiscoveryRequest(++generation, port, nowMs).also { active = it }
    }

    fun invalidate() {
        generation++
    }

    fun close() {
        closed = true
        invalidate()
    }

    fun complete(request: DesktopConnectionDiscoveryRequest, currentPort: Int?): DesktopConnectionDiscoveryCompletion {
        if (active !== request) return DesktopConnectionDiscoveryCompletion.IGNORE
        active = null
        return when {
            closed -> DesktopConnectionDiscoveryCompletion.IGNORE
            request.generation != generation || request.port != currentPort -> DesktopConnectionDiscoveryCompletion.STALE
            else -> DesktopConnectionDiscoveryCompletion.CURRENT
        }
    }
}
