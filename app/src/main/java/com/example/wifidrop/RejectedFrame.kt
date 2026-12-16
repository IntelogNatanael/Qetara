package com.example.wifidrop

import com.example.wifidrop.protocol.MAX_SECURE_FRAME_BYTES
import java.io.IOException
import java.io.InputStream
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit

/**
 * After the handshake a HELLO, MESSAGE or FILE sender writes exactly one frame before
 * waiting for a reply. Closing with that frame in flight can replace our refusal with
 * a TCP reset. Once the refusal is flushed, discard at most that one encrypted frame.
 * No decryption, payload parsing or callbacks. Called only on a socket about to close.
 */
internal fun discardRejectedFrame(
    socket: Socket,
    input: InputStream,
    macBytes: Int,
    nowNanos: () -> Long = System::nanoTime
) {
    val start = nowNanos()
    val scratch = ByteArray(4096)
    fun consume(count: Int): Boolean {
        var left = count
        while (left > 0) {
            // Bound the whole operation, including a fragmented length prefix.
            val remaining = TimeUnit.SECONDS.toNanos(1) - (nowNanos() - start)
            if (remaining <= 0) return false
            socket.soTimeout = TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1).toInt()
            val n = input.read(scratch, count - left, left)
            if (n <= 0) return false
            left -= n
        }
        return true
    }
    try {
        if (!consume(Int.SIZE_BYTES)) return
        var left = ByteBuffer.wrap(scratch).int
        if (left !in macBytes..(MAX_SECURE_FRAME_BYTES + macBytes)) return
        while (left > 0) {
            val chunk = minOf(left, scratch.size)
            if (!consume(chunk)) return
            left -= chunk
        }
    } catch (_: IOException) {
        // A timeout, peer disconnect or local cancellation must not mask the refusal.
    }
}
