package com.example.wifidrop.protocol.flash

import com.example.wifidrop.protocol.LocalNetworkIssue
import com.example.wifidrop.protocol.localNetworkIssue
import java.io.*
import java.net.*
import java.util.UUID
import java.util.concurrent.TimeUnit

internal const val FLASH_QUERY_WINDOW_MS = 10_000L
internal const val FLASH_QUERY_RETRY_MS = 1_500L

/** Small, nonce-correlated UDP discovery. Runs only for the lifetime of an explicit Flash activation. */
internal class FlashDiscovery(
    private val port: Int, private val ownPeer: () -> FlashPeer,
    private val onPeer: (FlashPeer, String) -> Unit, private val isActive: () -> Boolean,
    private val broadcastAddresses: () -> List<String> = ::defaultFlashBroadcastAddresses,
    bindAddress: InetAddress? = null,
    bindPort: Int = port,
    private val onFailure: (String?, LocalNetworkIssue?) -> Unit = { _, _ -> }
) : Closeable {
    private val socket = DatagramSocket(null).apply {
        try {
            reuseAddress = false
            broadcast = true
            bind(InetSocketAddress(bindAddress, bindPort))
        } catch (error: Exception) {
            close()
            throw error
        }
    }
    private class Query(val nonce: String, val bytes: ByteArray) {
        private val began = System.nanoTime()
        val ageMs get() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - began)
        @Volatile var sentTo: Set<String> = emptySet()
    }
    @Volatile private var query: Query? = null
    private var lastResponse = 0L
    @Volatile private var closed = false
    fun start() { Thread(::receive, "qetara-flash-discovery").apply { isDaemon = true; start() } }
    fun discover(isCurrent: (String) -> Boolean = { true }): String? {
        if (closed || !isActive()) return null
        if (query?.let { it.ageMs < 1_000 } == true) return null // At most one new search per second.
        val nonce = UUID.randomUUID().toString()
        val request = Query(nonce, packet { it.flashHeader(FLASH_DISCOVER); it.writeUTF(nonce) })
        query = request
        broadcast(request) { isCurrent(nonce) }
        return nonce
    }

    // A single lost datagram should not make a nearby device invisible for the entire search.
    // Reuse the original nonce and deadline. Retry only successful destinations still on the list.
    fun retryIfSilent(nonce: String, waiting: () -> Boolean) {
        val request = query ?: return
        if (request.nonce != nonce || request.sentTo.isEmpty() || !waiting()) return
        broadcast(request, request.sentTo, waiting)
    }

    private fun broadcast(request: Query, retryTargets: Set<String>? = null, waiting: () -> Boolean) {
        fun active() = !closed && query === request && request.ageMs < FLASH_QUERY_WINDOW_MS && isActive() && waiting()
        Thread({
            val sent = mutableSetOf<String>()
            sendFlashDiscoveryBroadcasts({
                val targets = broadcastAddresses()
                if (retryTargets == null) targets else targets.filter { it in retryTargets }
            }, ::active, { target ->
                socket.send(DatagramPacket(request.bytes, request.bytes.size, InetAddress.getByName(target), port))
                sent += target
            }, { issue ->
                // The first send succeeded. A missed retry must not invalidate its pending replies.
                if (retryTargets == null) onFailure(request.nonce, issue)
            })
            if (retryTargets == null) request.sentTo = sent
        }, "qetara-flash-broadcast").apply { isDaemon = true; start() }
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
                        if (requestNonce == query?.nonce) return@runCatching
                        val now = System.currentTimeMillis()
                        if (now - lastResponse < 200) return@runCatching // Bound reflection/flood responses globally.
                        lastResponse = now
                        val response = packet { it.flashHeader(FLASH_ANNOUNCE); it.writeUTF(requestNonce); writeFlashPeer(it, ownPeer()) }
                        if (isActive()) socket.send(DatagramPacket(response, response.size, packet.address, packet.port))
                    }
                    FLASH_ANNOUNCE -> {
                        val responseNonce = input.readUTF()
                        val current = query ?: return@runCatching
                        if (responseNonce != current.nonce || current.ageMs >= FLASH_QUERY_WINDOW_MS) return@runCatching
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
