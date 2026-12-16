package com.example.wifidrop

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.FileProvider
import com.example.wifidrop.protocol.flash.FLASH_PORT
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.BindException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket

/**
 * Opt-in production Android service bridge for FlashTextEmulatorSocketTest on the JVM.
 * Control: ADB forward tcp:39891 tcp:39891. Payload: forward tcp:39892 tcp:8989.
 * Start with -e scenario flash-text-service-sockets -e pc-host 10.0.2.2 on an isolated emulator.
 * The Windows test peer listens on host loopback:8989; only synthetic fixture text is exchanged.
 */
internal class FlashTextServiceSocketScenario(
    private val instrumentation: Instrumentation,
    private val pcHost: String
) {
    fun run() {
        val result = Bundle()
        val original = FlashAndroidRuntime.state.value
        val originalFiles = original.results.mapNotNull { it.file?.canonicalPath }.toSet()
        var activity: Activity? = null
        var activated = false
        val createdFiles = mutableSetOf<File>()
        val context = instrumentation.targetContext
        val fixture = File(context.filesDir, "flash-source-${java.util.UUID.randomUUID()}")
        val originalFile = File(fixture, "Notas de campo.txt")
        val bytesToSend = "Confirmación desde Android 🙂\r\n".toByteArray()
        val prepared = mutableListOf<File>()
        var sentAttachment = false
        try {
            check(original.phase == FlashAndroidPhase.OFF && !original.importing) { "Close Flash first" }
            check(original.selectedFiles.isEmpty() && original.textDraft.isEmpty())
            check(fixture.mkdir())
            originalFile.writeBytes(bytesToSend)
            val sourceUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", originalFile)
            fun attach(): File {
                onMain { FlashForegroundService.chooseFiles(listOf(sourceUri, sourceUri)) }
                await("file import") { !FlashAndroidRuntime.state.value.importing }
                val file = FlashAndroidRuntime.state.value.selectedFiles.single()
                check(file.canonicalFile.startsWith(context.noBackupFilesDir.canonicalFile))
                check(file.readBytes().contentEquals(bytesToSend))
                prepared.add(file)
                return file
            }
            activity = instrumentation.startActivitySync(Intent(context, FlashActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            instrumentation.runOnMainSync {
                FlashForegroundService.activate(context, "Qetara Android text QA")
                activated = true
            }
            await("production service active") { FlashAndroidRuntime.state.value.active }
            val firstAttachment = attach()
            ServerSocket(39891, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 120_000
                server.accept().use { socket ->
                    socket.soTimeout = 90_000
                    val input = DataInputStream(socket.getInputStream())
                    val output = DataOutputStream(socket.getOutputStream())
                    var done = false
                    while (!done) {
                        val command = input.readUTF()
                        val args = List(when (command) { "SEND_TEXT" -> 2; "UPDATE_TEXT" -> 1; "APPROVE" -> 3; else -> 0 }) {
                            input.readUTF()
                        }
                        val bytes = ByteArrayOutputStream()
                        val payload = DataOutputStream(bytes)
                        try {
                            onMain {
                                when (command) {
                                    "DISCOVER" -> FlashForegroundService.discoverPeers(pcHost)
                                    "SEND_TEXT" -> {
                                        val peer = checkNotNull(FlashAndroidRuntime.state.value.engine).peers.single { it.id == args[0] }
                                        FlashForegroundService.selectPeer(peer)
                                        FlashForegroundService.updateTextDraft(args[1])
                                        check(FlashAndroidRuntime.state.value.textDraft == args[1])
                                        FlashForegroundService.sendText()
                                    }
                                    "UPDATE_TEXT" -> FlashForegroundService.updateTextDraft(args[0])
                                    "SEND_FILE" -> {
                                        check(!sentAttachment && FlashAndroidRuntime.state.value.selectedFiles.single() == firstAttachment)
                                        FlashForegroundService.send()
                                        sentAttachment = true
                                    }
                                    "APPROVE" -> {
                                        val approval = checkNotNull(FlashAndroidRuntime.state.value.engine).approvals.single { it.requestId == args[0] }
                                        check(approval.verificationCode == args[1]) { "Bilateral verification codes differ" }
                                        val accept = args[2].toBooleanStrict()
                                        FlashForegroundService.approve(approval.requestId, accept)
                                        if (accept) check(FlashAndroidRuntime.state.value.confirmedOperationId == approval.operationId)
                                    }
                                    "STATE" -> {
                                        val state = FlashAndroidRuntime.state.value
                                        payload.writeBoolean(state.active)
                                        payload.writeUTF(state.phase.name)
                                        payload.writeUTF(state.status)
                                        payload.writeUTF(state.textDraft)
                                        payload.writeBoolean(state.sendingText)
                                        val peers = state.engine?.peers.orEmpty()
                                        payload.writeInt(peers.size)
                                        peers.forEach { payload.writeUTF(it.id); payload.writeUTF(it.label) }
                                        val approvals = state.engine?.approvals.orEmpty()
                                        payload.writeInt(approvals.size)
                                        approvals.forEach {
                                            payload.writeUTF(it.requestId); payload.writeUTF(it.fileName)
                                            payload.writeUTF(it.verificationCode); payload.writeBoolean(it.outgoing)
                                        }
                                        payload.writeInt(state.results.size)
                                        state.results.forEach {
                                            payload.writeUTF(it.id); payload.writeUTF(it.kind.name)
                                            payload.writeBoolean(it.textBody != null)
                                            it.textBody?.let(payload::writeUTF)
                                        }
                                    }
                                    "CLOSE" -> {
                                        val state = FlashAndroidRuntime.state.value
                                        check(!state.sendingText && state.engine?.operations?.isEmpty() == true)
                                        // A failed host test also asks us to stop. A partial exchange must not report PASS.
                                        val received = state.results.count { it.kind == FlashResultKind.RECEIVED && it.textBody != null }
                                        val delivered = state.results.count { it.kind == FlashResultKind.DELIVERED && it.textBody != null }
                                        val refused = state.results.count {
                                            it.outgoing && it.isTextMessage && it.kind in setOf(FlashResultKind.FAILED, FlashResultKind.CANCELLED)
                                        }
                                        val files = state.results.count { it.kind == FlashResultKind.DELIVERED && !it.isTextMessage }
                                        result.putInt("texts_received", received)
                                        result.putInt("texts_delivered", delivered)
                                        result.putInt("texts_refused", refused)
                                        check(received == 1 && delivered == 2 && refused == 1 && sentAttachment && files == 1) {
                                            "Incomplete Flash exchange: received=$received delivered=$delivered refused=$refused files=$files"
                                        }
                                        check(state.confirmedOperationId == null)
                                        check(state.results.filter { it.textBody != null }.all { result ->
                                            result.peer != null && result.outgoing == (result.kind != FlashResultKind.RECEIVED)
                                        })
                                    }
                                    "ABORT" -> error("Desktop check stopped before completing the exchange")
                                    else -> error("Unknown fixture command: $command")
                                }
                            }
                            output.writeUTF("OK")
                            output.write(bytes.toByteArray())
                        } catch (failure: Throwable) {
                            output.writeUTF("ERROR")
                            output.writeUTF(failure.stackTraceToString().take(8000))
                            throw failure
                        } finally {
                            FlashAndroidRuntime.state.value.results.mapNotNullTo(createdFiles) { it.file }
                            output.flush()
                        }
                        done = command == "CLOSE"
                    }
                }
            }
            val staging = (context.applicationContext as QetaraApplication).flashStaging
            await("outgoing text cleanup") { staging.texts.listFiles()?.isEmpty() == true }
            await("confirmed file cleanup") { !firstAttachment.exists() && FlashAndroidRuntime.state.value.selectedFiles.isEmpty() }
            result.putBoolean("attachment_confirmed_and_cleaned", true)
            val retained = attach()
            // Restart immediately after the real transfers, while accepted sockets may
            // still be in TIME_WAIT. A fresh identity must not inherit any conversation.
            val intended = checkNotNull(FlashAndroidRuntime.state.value.selectedPeer)
            val previousId = checkNotNull(FlashAndroidRuntime.state.value.engine).localId
            onMain { FlashForegroundService.deactivate() }
            await("service stopped after exchange") { FlashAndroidRuntime.state.value.phase == FlashAndroidPhase.OFF }
            onMain { FlashForegroundService.activate(context, "Qetara Android text QA") }
            await("immediate restart after exchange") { FlashAndroidRuntime.state.value.active }
            val restarted = FlashAndroidRuntime.state.value
            val session = checkNotNull(restarted.engine)
            check(session.port == FLASH_PORT && session.localId.isNotBlank() && session.localId != previousId)
            check(session.approvals.isEmpty() && restarted.confirmedOperationId == null && restarted.selectedPeer == null)
            check(restarted.results.none { it.isTextMessage })
            check(restarted.selectedFiles.single() == retained && retained.readBytes().contentEquals(bytesToSend))
            check(intended.sameDestination(restarted.draftDestination))
            onMain { FlashForegroundService.removeFile(retained) }
            await("removed attachment cleanup") { !retained.exists() && FlashAndroidRuntime.state.value.selectedFiles.isEmpty() }
            val reattached = attach()
            check(reattached != retained)
            onMain { FlashForegroundService.clearFiles() }
            await("cleared attachment cleanup") { !reattached.exists() && FlashAndroidRuntime.state.value.selectedFiles.isEmpty() }
            check(originalFile.readBytes().contentEquals(bytesToSend))
            result.putBoolean("prepared_selection_preserved_and_cleaned", true)
            // Reopening a closed port must never allow a second live listener.
            ServerSocket().use { other ->
                other.reuseAddress = true
                val failure = runCatching { other.bind(InetSocketAddress(FLASH_PORT)) }.exceptionOrNull()
                check(failure is BindException) { "Expected exclusive TCP listener, got $failure" }
            }
            result.putBoolean("immediate_restart_exclusive_new_session", true)
            result.putString("result", "PASS")
            result.putString("transport", "Production Android FlashForegroundService <-> JVM controller; real Noise TCP; bilateral approvals")
        } catch (failure: Throwable) {
            result.putString("result", "FAIL")
            result.putString("failure", failure.stackTraceToString())
        } finally {
            FlashAndroidRuntime.state.value.results.mapNotNullTo(createdFiles) { it.file }
            if (activated) {
                instrumentation.runOnMainSync { FlashForegroundService.deactivate() }
                runCatching { await("service stopped") { FlashAndroidRuntime.state.value.phase == FlashAndroidPhase.OFF } }
                    .onFailure { result.putString("result", "FAIL"); result.putString("cleanup_failure", it.toString()) }
            }
            FlashAndroidRuntime.state.value.results.mapNotNullTo(createdFiles) { it.file }
            prepared.forEach { file ->
                if (file.exists()) (context.applicationContext as QetaraApplication).flashStaging.discard(file)
            }
            if (!fixture.deleteRecursively()) result.putString("result", "FAIL")
            val receivedRoot = File(context.getExternalFilesDir(null) ?: context.filesDir, "WifiDropReceived").canonicalFile
            val cleaned = createdFiles.filter { it.canonicalPath !in originalFiles }.all { file ->
                val safe = file.canonicalFile.parentFile == receivedRoot
                safe && (!file.exists() || file.delete())
            }
            result.putBoolean("created_received_files_removed", cleaned)
            if (!cleaned) result.putString("result", "FAIL")
            instrumentation.runOnMainSync {
                activity?.finish()
                if (activated && FlashAndroidRuntime.state.value.phase == FlashAndroidPhase.OFF) FlashAndroidRuntime.update { original }
            }
            val restored = FlashAndroidRuntime.state.value == original
            result.putBoolean("process_state_restored", restored)
            if (!restored) result.putString("result", "FAIL")
            instrumentation.finish(if (result.getString("result") == "PASS") Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
        }
    }

    private fun await(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { "Timed out: $description; ${FlashAndroidRuntime.state.value.status}" }
            SystemClock.sleep(50)
        }
    }

    private fun onMain(action: () -> Unit) {
        var outcome: Result<Unit>? = null
        instrumentation.runOnMainSync { outcome = runCatching(action) }
        checkNotNull(outcome).getOrThrow()
    }
}
