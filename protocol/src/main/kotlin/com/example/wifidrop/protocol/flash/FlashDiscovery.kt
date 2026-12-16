package com.example.wifidrop.protocol.flash

import com.example.wifidrop.protocol.LocalNetworkIssue
import com.example.wifidrop.protocol.localNetworkIssue
import java.io.*
import java.net.*
import java.util.UUID

internal const val FLASH_QUERY_WINDOW_MS = 10_000L

/** Small, nonce-correlated UDP discovery. Runs only for the lifetime of an explicit Flash activation. */
internal class FlashDiscovery(
    private val port: Int, private val ownPeer: () -> FlashPeer,
    private val onPeer: (FlashPeer, String) -> Unit, private val isActive: () -> Boolean,
    private val broadcastAddresses: () -> List<String> = ::defaultFlashBroadcastAddresses,
    bindAddress: InetAddress? = null,
    private val onFailure: (String?, LocalNetworkIssue?) -> Unit = { _, _ -> }
) : Closeable {
    private val socket = DatagramSocket(null).apply {
        try {
            reuseAddress = false
            broadcast = true
            bind(InetSocketAddress(bindAddress, this@FlashDiscovery.port))
        } catch (error: Exception) {
            close()
            throw error
        }
    }
    @Volatile private var nonce: String = ""
    @Volatile private var queryUntil = 0L
    private var lastResponse = 0L
    @Volatile private var closed = false
    fun start() { Thread(::receive, "qetara-flash-discovery").apply { isDaemon = true; start() } }
    fun discover(): String? {
        if (closed || !isActive()) return null
        val now = System.currentTimeMillis()
        if (now < queryUntil - FLASH_QUERY_WINDOW_MS + 1_000) return null // At most once a second.
        val query = UUID.randomUUID().toString()
        nonce = query
        queryUntil = now + FLASH_QUERY_WINDOW_MS
        val bytes = packet { it.flashHeader(FLASH_DISCOVER); it.writeUTF(query) }
        Thread({
            sendFlashDiscoveryBroadcasts(broadcastAddresses, { !closed && isActive() }, { target ->
                socket.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(target), port))
            }, { onFailure(query, it) })
        }, "qetara-flash-broadcast").apply { isDaemon = true; start() }
        return query
    }
    private fun receive() {
        val buffer = ByteArray(1024)
        while (!closed && isActive()) {
            val packet = DatagramPacket(buffer, buffer.size)
            try { socket.receive(packet) } catch (error: IOException) {
                if (!closed && isActive()) onFailure(null, localNetworkIssue(error))
                break
            }
            if (packet.length >= buffer.size || !isActive()) continue
            runCatching {
                val address = requireFlashAddress(packet.address.hostAddress ?: "")
                val input = DataInputStream(ByteArrayInputStream(packet.data, packet.offset, packet.length))
                when (input.flashKind()) {
                    FLASH_DISCOVER -> {
                        val requestNonce = input.readUTF(); input.requireEnd()
                        require(UUID.fromString(requestNonce).toString() == requestNonce)
                        // A broadcast may be echoed back to its sender. It must not consume the
                        // reply budget when two devices start searching at the same time.
                        if (requestNonce == nonce) return@runCatching
                        val now = System.currentTimeMillis()
                        if (now - lastResponse < 200) return@runCatching // Bound reflection/flood responses globally.
                        lastResponse = now
                        val response = packet { it.flashHeader(FLASH_ANNOUNCE); it.writeUTF(requestNonce); writeFlashPeer(it, ownPeer()) }
                        if (isActive()) socket.send(DatagramPacket(response, response.size, packet.address, packet.port))
                    }
                    FLASH_ANNOUNCE -> {
                        val responseNonce = input.readUTF()
                        if (responseNonce != nonce || System.currentTimeMillis() > queryUntil) return@runCatching
                        val peer = readFlashPeer(input, address); input.requireEnd()
                        if (isActive()) onPeer(peer, responseNonce)
                    }
                }
            }
        }
    }
    override fun close() { closed = true; socket.close() }
    private fun packet(write: (DataOutputStream) -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream(); DataOutputStream(bytes).use(write); return bytes.toByteArray()
    }
}

internal fun defaultFlashBroadcastAddresses(): List<String> {
    val targets = linkedSetOf("255.255.255.255")
    runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { network ->
            runCatching {
                if (network.isUp && !network.isLoopback && !network.isPointToPoint) {
                    network.interfaceAddresses.mapNotNullTo(targets) { it.broadcast?.hostAddress }
                }
            }
        }
    }
    return targets.toList()
}

/** A failed interface must not hide another successful send; silence is not proof of failure. */
internal fun sendFlashDiscoveryBroadcasts(
    targets: () -> List<String>, isActive: () -> Boolean,
    send: (String) -> Unit, onFailure: (LocalNetworkIssue?) -> Unit
) {
    if (!isActive()) return
    val destinations = try {
        targets().distinct()
    } catch (error: Exception) {
        if (isActive()) onFailure(localNetworkIssue(error))
        return
    }
    var sent = false
    val issues = mutableSetOf<LocalNetworkIssue?>()
    destinations.forEach { address ->
        if (!isActive()) return
        try {
            send(address)
            sent = true
        } catch (error: Exception) {
            issues += localNetworkIssue(error)
        }
    }
    // Different adapters can fail for different reasons. Only report an agreed cause.
    if (!sent && isActive()) onFailure(issues.singleOrNull())
}
