package com.example.wifidrop.pc

import com.example.wifidrop.protocol.flash.FlashConfig
import com.example.wifidrop.protocol.flash.FlashEngine
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import org.junit.runner.JUnitCore

/** Opt-in only. Both debug APKs must already be installed on a disposable Android emulator. */
internal object EmulatorInteractions {
    private const val RUNNER = "io.github.intelognatanael.qetara.test/com.example.wifidrop.ReceivedFileOpenInstrumentation"

    @JvmStatic fun main(args: Array<String>) {
        val serial = args.firstOrNull().orEmpty()
        require(Regex("emulator-[0-9]+").matches(serial)) { "Specify a disposable emulator with -PqaEmulator=emulator-NNNN" }
        check(System.getenv("QETARA_FLASH_ANDROID_HOST").isNullOrBlank()) { "Only loopback fixtures are supported" }
        val output = File(args[1], System.currentTimeMillis().toString())
        check(output.mkdirs())
        val adb = Emulator(serial, output)
        check(adb.command("shell", "getprop", "ro.kernel.qemu").trim() == "1") { "Expected an Android emulator" }
        check(adb.command("shell", "pm", "list", "instrumentation").contains(RUNNER)) { "Install both debug APKs first" }
        println("Android reports in $output")
        val mode = args.getOrNull(2) ?: "suite"
        require(mode in setOf("suite", "allowed", "blocked", "manual")) {
            "Use -PqaDiscovery=allowed, blocked or manual for discovery alone"
        }
        if (mode != "manual") adb.checkDiscovery(blocked = mode == "blocked")
        if (mode == "suite" || mode == "manual") adb.checkDiscovery(blocked = false, silentUdp = true)
        if (mode != "suite") return
        adb.mapping("forward", 39891, 39891) {
            adb.mapping("forward", 39892, 39892) {
                adb.mapping("reverse", 39893, 39893) {
                    adb.checkScenario("session-sockets", SessionEmulatorSocketTest::class.java)
                    adb.checkScenario("flash-sockets", FlashEmulatorSocketTest::class.java)
                }
            }
            adb.mapping("forward", 39892, 8989) {
                adb.checkScenario("flash-text-service-sockets", FlashTextEmulatorSocketTest::class.java)
            }
        }
    }

    private class Emulator(private val serial: String, private val output: File) {
        private fun process(vararg args: String) =
            ProcessBuilder("adb", "-s", serial, *args).redirectErrorStream(true)

        fun command(vararg args: String): String {
            val child = process(*args).start()
            try {
                check(child.waitFor(15, TimeUnit.SECONDS)) { "ADB timed out for $serial" }
                val response = child.inputStream.bufferedReader().use { it.readText() }
                check(child.exitValue() == 0) { "ADB failed on $serial. $response" }
                return response
            } finally {
                if (child.isAlive) child.destroy()
            }
        }

        fun mapping(direction: String, from: Int, to: Int, action: () -> Unit) {
            command(direction, "--no-rebind", "tcp:$from", "tcp:$to")
            try {
                action()
            } finally {
                command(direction, "--remove", "tcp:$from")
            }
        }

        fun checkDiscovery(blocked: Boolean, silentUdp: Boolean = false) {
            // No port mapping here. Both the TCP and UDP responders are on Windows loopback only.
            val engine = FlashEngine("Windows QA", output, config = FlashConfig(port = 0, discoveryPort = 39895,
                bindAddress = "127.0.0.1", lifetimeMs = 60_000, discoveryEnabled = !silentUdp,
                discoveryBroadcastAddresses = { emptyList() }))
            // In manual mode, receive the actual query but withhold only the UDP reply.
            // The same device must still be discoverable over its normal TCP listener.
            val sink = if (silentUdp) DatagramSocket(InetSocketAddress("127.0.0.1", 39895)) else null
            try {
                val local = engine.start()
                val log = File(output, if (silentUdp) "flash-emulator-manual.txt" else "flash-emulator-discovery.txt")
                val android = process("shell", "am", "instrument", "-w", "-r",
                    "-e", "scenario", "flash-emulator-discovery", "-e", "blocked", blocked.toString(),
                    "-e", "silent-udp", silentUdp.toString(),
                    "-e", "peer-id", local.localId, "-e", "peer-port", local.port.toString(), RUNNER)
                    .redirectOutput(log).start()
                try {
                    check(android.waitFor(45, TimeUnit.SECONDS) && android.exitValue() == 0) { "Discovery runner failed. See $log" }
                    val lines = log.readLines()
                    check("INSTRUMENTATION_RESULT: result=PASS" in lines && "INSTRUMENTATION_CODE: -1" in lines) {
                        "Unexpected discovery result (blocked=$blocked, silentUdp=$silentUdp). See $log"
                    }
                    check(engine.snapshot().operations.isEmpty())
                    if (sink != null) {
                        val query = DatagramPacket(ByteArray(1024), 1024)
                        sink.soTimeout = 2_000
                        sink.receive(query)
                        check(query.address.isLoopbackAddress && query.length > 0)
                        println("PASS UDP query received without a reply, manual TCP found the same PC")
                    } else println("PASS directed UDP and manual TCP discovery, blocked=$blocked")
                } finally {
                    if (android.isAlive) android.destroy()
                }
            } finally {
                sink?.close()
                engine.stop()
            }
        }

        fun checkScenario(scenario: String, test: Class<*>) {
            val log = File(output, "$scenario.txt")
            val args = if (scenario == "flash-text-service-sockets") arrayOf("-e", "pc-host", "10.0.2.2")
                else emptyArray()
            val android = process("shell", "am", "instrument", "-w", "-r", "-e", "scenario", scenario, *args, RUNNER)
                .redirectOutput(log).start()
            try {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(55)
                val listening = Regex("""(?m)^LISTEN\s+.*:39891\s""")
                while (!listening.containsMatchIn(command("shell", "ss", "-ltn"))) {
                    check(android.isAlive && System.nanoTime() < deadline) { "Fixture did not start. See $log" }
                    Thread.sleep(250)
                }
                val result = JUnitCore.runClasses(test)
                result.failures.forEach { System.err.println(it.trace) }
                check(result.wasSuccessful() && result.runCount == 1 && result.assumptionFailureCount == 0) {
                    "The Windows/JVM check did not pass. See $log"
                }
                check(android.waitFor(30, TimeUnit.SECONDS) && android.exitValue() == 0) { "Runner failed. See $log" }
                val lines = log.readLines()
                check("INSTRUMENTATION_RESULT: result=PASS" in lines && "INSTRUMENTATION_CODE: -1" in lines) {
                    "The Android check did not pass. See $log"
                }
                if (scenario == "flash-text-service-sockets") {
                    check("INSTRUMENTATION_RESULT: texts_received=1" in lines)
                    check("INSTRUMENTATION_RESULT: texts_delivered=2" in lines)
                    check("INSTRUMENTATION_RESULT: texts_refused=1" in lines)
                    check("INSTRUMENTATION_RESULT: created_received_files_removed=true" in lines)
                    check("INSTRUMENTATION_RESULT: process_state_restored=true" in lines)
                    check("INSTRUMENTATION_RESULT: immediate_restart_exclusive_new_session=true" in lines)
                    check("INSTRUMENTATION_RESULT: attachment_confirmed_and_cleaned=true" in lines)
                    check("INSTRUMENTATION_RESULT: prepared_selection_preserved_and_cleaned=true" in lines)
                }
                println("PASS $scenario on both endpoints")
            } finally {
                if (android.isAlive && !android.waitFor(5, TimeUnit.SECONDS)) android.destroy()
            }
        }
    }
}
