package com.example.wifidrop.pc

import com.example.wifidrop.protocol.flash.FlashPeer
import java.text.Normalizer
import java.util.Locale

internal fun FlashPeer.sameFlashEndpoint(other: FlashPeer): Boolean =
    id == other.id && address == other.address && port == other.port

internal fun FlashPeer.displayName() = label.ifBlank { flashCopy("Equipo Flash", "Flash device") }
internal fun FlashPeer.endpoint() = "$address:$port"

// A large batch must never displace an active operation and its Cancel action.
internal const val DESKTOP_FLASH_RECENT_LIMIT = 20
internal fun recentFlashTransfers(entries: List<DesktopFlashTransfer>): List<DesktopFlashTransfer> {
    if (entries.size <= DESKTOP_FLASH_RECENT_LIMIT) return entries
    var toDrop = entries.count { !it.busy } - DESKTOP_FLASH_RECENT_LIMIT
    return entries.filterNot { !it.busy && toDrop-- > 0 }
}

private val combiningMarks = Regex("\\p{M}+")
internal fun String.searchKey() = Normalizer.normalize(trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(combiningMarks, "")

/** Search never changes the active receiver. A label or reused address alone is not a conversation. */
internal fun flashConversation(
    recentFirst: List<DesktopFlashTransfer>,
    peer: FlashPeer?,
    query: String
): List<DesktopFlashTransfer> {
    val key = query.searchKey()
    return recentFirst.filter { entry ->
        !entry.busy && (peer == null || entry.peer?.sameFlashEndpoint(peer) == true) &&
            (key.isEmpty() || key in entry.peerLabel.searchKey() ||
                key in entry.peer?.endpoint().orEmpty() ||
                key in (entry.textBody ?: entry.displayName).searchKey())
    }
}

// The compact shortcut must never preview text from a different activation or device.
internal data class FlashChatPreview(val count: Int, val latest: DesktopFlashTransfer?, val otherCount: Int) {
    val detail: DesktopFlashTransfer? get() = latest?.takeIf {
        it.phase != DesktopFlashPhase.COMPLETE || it.receiptUnconfirmed
    }
}

internal fun flashChatPreview(recent: List<DesktopFlashTransfer>, scope: FlashPeer?): FlashChatPreview {
    val visible = flashConversation(recent, scope, "")
    return FlashChatPreview(visible.size, visible.firstOrNull(), recent.count { !it.busy } - visible.size)
}

internal fun List<FlashPeer>.liveMatch(peer: FlashPeer, now: Long): FlashPeer? =
    firstOrNull { it.expiresAtMs > now && it.sameFlashEndpoint(peer) }

internal data class FlashManualTarget(val address: String, val port: Int)

internal fun desktopFlashAddress(raw: String): String? {
    val parts = raw.trim().replace(',', '.').split('.')
    if (parts.size != 4 || parts.any { it.length !in 1..3 || !it.all { c -> c in '0'..'9' } }) return null
    val octets = parts.map { it.toInt() }
    if (octets.any { it !in 0..255 }) return null
    val (a, b) = octets
    if (a != 10 && a != 127 && !(a == 172 && b in 16..31) && !(a == 192 && b == 168) &&
        !(a == 169 && b == 254)) return null
    return octets.joinToString(".")
}

internal fun desktopFlashManualTarget(address: String, port: String, localAddresses: List<String>): FlashManualTarget? {
    val ip = desktopFlashAddress(address) ?: return null
    if (ip.startsWith("127.") || localAddresses.any { ip == desktopFlashAddress(it) }) return null
    val digits = port.trim()
    if (digits.length !in 1..5 || !digits.all { it in '0'..'9' }) return null
    val number = digits.toInt().takeIf { it in 1..65535 } ?: return null
    return FlashManualTarget(ip, number)
}
