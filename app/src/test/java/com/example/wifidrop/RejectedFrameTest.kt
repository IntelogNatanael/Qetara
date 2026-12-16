package com.example.wifidrop

import com.example.wifidrop.protocol.MAX_SECURE_FRAME_BYTES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class RejectedFrameTest {
    private val macBytes = 16

    @Test fun handlesSplitLengthAndBodyWithoutReadingTheNextFrame() {
        val size = 4177
        val bytes = ByteBuffer.allocate(4 + size + 1).putInt(size).put(ByteArray(size)).put(42).array()
        val input = object : ByteArrayInputStream(bytes) {
            override fun read(b: ByteArray, off: Int, len: Int) = super.read(b, off, minOf(1, len))
        }
        Socket().use { discardRejectedFrame(it, input, macBytes) { 0L } }
        assertEquals(42, input.read())
    }

    @Test fun malformedLengthsNeverConsumeTheBody() {
        for (length in listOf(-1, 0, macBytes - 1, MAX_SECURE_FRAME_BYTES + macBytes + 1, Int.MAX_VALUE)) {
            val input = ByteArrayInputStream(ByteBuffer.allocate(5).putInt(length).put(42).array())
            Socket().use { discardRejectedFrame(it, input, macBytes) }
            assertEquals(42, input.read())
        }
    }

    @Test fun prefixAndPayloadShareOneDeadlineEvenIfBytesKeepComing() {
        var time = 0L
        val input = object : ByteArrayInputStream(ByteBuffer.allocate(20).putInt(16).array()) {
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                time += TimeUnit.MILLISECONDS.toNanos(200)
                return super.read(b, off, 1)
            }
        }
        Socket().use {
            discardRejectedFrame(it, input, macBytes) { time }
            assertEquals(200, it.soTimeout)
        }
        assertEquals(15, input.available())
    }

    @Test fun closedSocketOrTruncatedFrameDoesNotReplaceTheOriginalRefusal() {
        val prefix = ByteBuffer.allocate(4).putInt(macBytes).array()
        Socket().use { socket ->
            discardRejectedFrame(socket, ByteArrayInputStream(prefix), macBytes)
            socket.close()
            discardRejectedFrame(socket, ByteArrayInputStream(prefix), macBytes)
        }
    }

    @Test fun senderCanFinishItsPendingFrameAfterTheReplyIsFlushed() {
        val address = InetAddress.getLoopbackAddress()
        ServerSocket(0, 1, address).use { listener ->
            Socket(address, listener.localPort).use { client ->
                client.soTimeout = 3_000
                val peer = listener.accept()
                val finished = CompletableFuture.runAsync {
                    peer.use {
                        val output = DataOutputStream(it.getOutputStream())
                        output.writeUTF("confirmacion_host_requerida")
                        output.flush()
                        discardRejectedFrame(it, it.getInputStream(), macBytes)
                    }
                }
                val input = DataInputStream(client.getInputStream())
                assertEquals("confirmacion_host_requerida", input.readUTF())
                val output = DataOutputStream(client.getOutputStream())
                output.writeInt(8193)
                output.write(ByteArray(8193))
                output.flush()
                finished.get(3, TimeUnit.SECONDS)
                assertTrue(peer.isClosed)
                assertEquals(-1, input.read())
            }
        }
    }
}
