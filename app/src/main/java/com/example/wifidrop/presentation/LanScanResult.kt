package com.example.wifidrop.presentation

import com.example.wifidrop.KnownPeerSnapshot
import com.example.wifidrop.WifiLanSnapshot

/** Observations from a completed search. Silence does not revoke trust or close a session. */
data class LanScanResult(
    val startedAtMs: Long,
    val noReply: Set<String>
) {
    fun stillUnanswered(peers: List<KnownPeerSnapshot>): Set<String> =
        noReply - peers.asSequence().filter { it.lastSeenAtMs >= startedAtMs }.map { it.ip }.toSet()
}

internal fun WifiLanSnapshot.matchesScan(original: WifiLanSnapshot): Boolean =
    connected && !ipv4.isNullOrBlank() && this == original

internal fun completedLanScan(
    startedAtMs: Long, original: WifiLanSnapshot, current: WifiLanSnapshot,
    candidates: List<String>, replies: Collection<String>
): LanScanResult? {
    if (!current.matchesScan(original) || candidates.isEmpty()) return null
    return LanScanResult(startedAtMs, candidates.toSet() - replies.toSet())
}
