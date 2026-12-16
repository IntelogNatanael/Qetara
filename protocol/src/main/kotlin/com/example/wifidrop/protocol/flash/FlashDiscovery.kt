package com.example.wifidrop.protocol.flash

import java.io.*
import java.net.*
import java.util.UUID

/** Small, nonce-correlated UDP discovery. Runs only for the lifetime of an explicit Flash activation. */
internal class FlashDiscovery(
    private val port: Int, private val ownPeer: () -> FlashPeer,
    private val onPeer: (FlashPeer) -> Unit, private val isActive: () -> Boolean,
    private val broadcastAddresses: () -> List<String> = ::defaultFlashBroadcastAddresses,
    private val onFailure: () -> Unit = {}
) : Closeable {
    private val socket = DatagramSocket(null).apply {
        try {
            reuseAddress = false
            broadcast = true
            bind(InetSocketAddress(this@FlashDiscovery.port))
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
    fun discover() {
        if (closed || !isActive()) return
        val now = System.currentTimeMillis()
        if (now < queryUntil - 9_000) return // At most one user-triggered broadcast per second.
        nonce = UUID.randomUUID().toString(); queryUntil = now + 10_000
        val bytes = packet { it.flashHeader(FLASH_DISCOVER); it.writeUTF(nonce) }
        Thread({
            sendFlashDiscoveryBroadcasts(broadcastAddresses, { !closed && isActive() }, { target ->
                socket.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(target), port))
            }, onFailure)
        }, "qetara-flash-broadcast").apply { isDaemon = true; start() }
    }
    private fun receive() {
        val buffer = ByteArray(1024)
        while (!closed && isActive()) {
            val packet = DatagramPacket(buffer, buffer.size)
            try { socket.receive(packet) } catch (_: IOException) {
                if (!closed && isActive()) onFailure()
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
                        if (isActive()) onPeer(peer)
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
    send: (String) -> Unit, onFailure: () -> Unit
) {
    if (!isActive()) return
    val destinations = runCatching { targets().distinct() }.getOrDefault(emptyList())
    var sent = false
    destinations.forEach { address ->
        if (!isActive()) return
        if (runCatching { send(address) }.isSuccess) sent = true
    }
    if (!sent && isActive()) onFailure()
}
