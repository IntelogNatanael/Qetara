package com.example.wifidrop

import android.app.Activity
import android.app.Instrumentation
import android.os.Build
import android.os.Bundle
import com.example.wifidrop.protocol.flash.FlashConfig
import com.example.wifidrop.protocol.flash.FlashEngine
import com.example.wifidrop.protocol.flash.FlashListener
import com.example.wifidrop.protocol.flash.FlashSearchPhase
import com.example.wifidrop.protocol.flash.FlashState
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/** A directed datagram to the emulator's host alias. Broadcast delivery requires a separate physical test. */
internal class FlashEmulatorDiscoveryScenario(private val instrumentation: Instrumentation) {
    fun run(args: Bundle) {
        val result = Bundle()
        val host = "10.0.2.2"
        val states = LinkedBlockingQueue<FlashState>()
        val directory = File(instrumentation.targetContext.noBackupFilesDir, "flash-discovery-${System.nanoTime()}")
        val engine = FlashEngine("Android QA", directory, object : FlashListener {
            override fun onState(state: FlashState) {
                if (state.search != null && state.search?.phase != FlashSearchPhase.SEARCHING) states.offer(state)
            }
        }, FlashConfig(port = 0, discoveryPort = 39895, lifetimeMs = 60_000, handshakeTimeoutMs = 3_000,
            discoveryBroadcastAddresses = { listOf(host) }))
        try {
            check(Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") { "Requires a disposable emulator" }
            val blocked = checkNotNull(args.getString("blocked")?.toBooleanStrictOrNull())
            val silentUdp = args.getString("silent-udp") == "true"
            check(!blocked || !silentUdp)
            val id = checkNotNull(args.getString("peer-id"))
            val port = checkNotNull(args.getString("peer-port")).toInt()
            check(directory.mkdir())
            engine.start()
            engine.discover()
            val udp = checkNotNull(states.poll(16, TimeUnit.SECONDS)) { "UDP search did not terminate" }
            result.putString("udp", udp.search?.phase?.name)
            check(udp.operations.isEmpty() && udp.approvals.isEmpty())
            if (blocked || silentUdp) {
                check(udp.search?.phase == FlashSearchPhase.NO_REPLY && udp.peers.isEmpty())
            } else {
                check(udp.search?.phase == FlashSearchPhase.FOUND && udp.search?.peerId == id)
                val peer = udp.peers.single()
                check(peer.id == id && peer.address == host && peer.port == port)
            }
            engine.discoverAt(host, port)
            val tcp = checkNotNull(states.poll(8, TimeUnit.SECONDS)) { "IP search did not terminate" }
            result.putString("tcp", tcp.search?.phase?.name)
            check(tcp.operations.isEmpty() && tcp.approvals.isEmpty() && tcp.search?.address == host)
            if (blocked) {
                check(tcp.search?.phase == FlashSearchPhase.FAILED && tcp.peers.isEmpty())
            } else {
                val peer = checkNotNull(tcp.search?.result(tcp.peers))
                check(tcp.peers.single() == peer && peer.id == id && peer.address == host && peer.port == port)
            }
            result.putString("result", "PASS")
        } catch (failure: Throwable) {
            result.putString("result", "FAIL")
            result.putString("failure", failure.stackTraceToString())
        } finally {
            engine.stop()
            if (directory.exists() && !directory.delete()) result.putString("result", "FAIL")
            instrumentation.finish(if (result.getString("result") == "PASS") Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
        }
    }
}
