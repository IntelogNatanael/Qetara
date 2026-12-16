package com.example.wifidrop

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import com.example.wifidrop.ChatMessageScopeCodec.DecodedChatPayload
import com.example.wifidrop.presentation.P2pSessionState
import com.example.wifidrop.presentation.SessionCredentialDraft
import com.example.wifidrop.presentation.SessionInput
import com.example.wifidrop.presentation.editSessionInput
import com.example.wifidrop.presentation.editorValues
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** USB control, disposable identities and files. Only session-lan-sockets opts into Wi-Fi payloads. */
internal class SessionSocketScenario(private val runner: Instrumentation, private val lan: Boolean) {
    private val loopback = InetAddress.getByName("127.0.0.1")
    private val base = runner.targetContext
    private val prefix = "session-qa-" + UUID.randomUUID()
    private val root = File(base.noBackupFilesDir, prefix)
    private val preferences = mutableSetOf<String>()
    private val context = object : ContextWrapper(base) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val scoped = "$prefix-$name"
            synchronized(preferences) { preferences.add(scoped) }
            return base.getSharedPreferences(scoped, Context.MODE_PRIVATE)
        }
    }

    fun run() {
        val result = Bundle()
        val outcome = runCatching {
            check(root.mkdir())
            try {
                ServerSocket(39891, 1, loopback).use { control ->
                    control.soTimeout = 90_000
                    control.accept().use { pc ->
                        pc.soTimeout = 60_000
                        runBlocking {
                            exercise(DataInputStream(pc.getInputStream()), DataOutputStream(pc.getOutputStream()))
                        }
                    }
                }
            } finally {
                val clean = root.deleteRecursively()
                val removed = preferences.map { base.deleteSharedPreferences(it) }
                check(clean && removed.all { it }) { "Could not clear the session fixture" }
                result.putBoolean("created_fixtures_removed", true)
                result.putString("transport", if (lan) "LAN_TCP" else "ADB_FORWARDED")
            }
        }
        outcome.exceptionOrNull()?.let { result.putString("error", it.stackTraceToString().take(1800)) }
        result.putString("result", if (outcome.isSuccess) "PASS" else "FAIL")
        runner.finish(if (outcome.isSuccess) Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }

    private suspend fun exercise(input: DataInputStream, output: DataOutputStream) = coroutineScope {
        check(input.readUTF() == if (lan) "qetara-test-session-lan-v1" else "qetara-test-session-v2")
        // Four bytes per address on the USB control stream. Never resolve a name or bind a wildcard.
        fun readLanAddress(): InetAddress = InetAddress.getByAddress(ByteArray(4).also { input.readFully(it) })
            .also { check(it.isSiteLocalAddress) }
        val bind = if (lan) readLanAddress() else loopback
        val target = if (lan) readLanAddress() else loopback
        if (lan) {
            val wifi = checkNotNull(NetworkInterface.getByInetAddress(bind))
            check(wifi.isUp && !wifi.isLoopback && !wifi.isPointToPoint && bind != target)
            check(NetworkInterface.getByInetAddress(target) == null)
        }
        val host = checkNotNull(target.hostAddress)
        val pcId = input.readUTF()
        val localId = LocalDeviceIdentity.getOrCreate(context)
        val token = FileTransfer.randomToken()
        val pin = TransferSecurity.randomPin()
        val approve = AtomicBoolean(false)
        val prompts = AtomicInteger()
        val incoming = CopyOnWriteArrayList<DecodedChatPayload>()
        val received = CopyOnWriteArrayList<File>()
        val failures = CopyOnWriteArrayList<Throwable>()
        val ready = CompletableDeferred<Unit>()
        val receiver = launch(Dispatchers.IO) {
            FileTransfer.receiveLoop(
                context, File(root, "inbox"), token, pin, System.currentTimeMillis() + 180_000,
                isPeerTrusted = { TrustedPeerStore.isTrusted(context, it) },
                isGlobalLanJoined = { true },
                isNoiseKeyCompatible = { id, key -> TrustedPeerStore.isNoiseKeyCompatible(context, id, key) },
                port = 39892, bindAddress = bind,
                onStatus = {}, onPeerSeen = { _, _, _, _ -> },
                onCredentialsRequested = { id, _, label, _, key ->
                    check(id == pcId)
                    prompts.incrementAndGet()
                    approve.get() && TrustedPeerStore.trustWithNoiseKey(context, id, label, key)
                },
                onTrustRequired = { _, _, _ -> },
                onMessageReceived = { id, _, _, raw, _ ->
                    check(id == pcId)
                    incoming.add(ChatMessageScopeCodec.decodeFromTransport(raw))
                },
                onProgress = { _, _, _ -> }, onFileReceived = { file, _, _, _ -> received.add(file) },
                onListening = { ready.complete(Unit) }, onReceiveFailed = { _, error -> failures.add(error) }
            )
        }
        try {
            withTimeout(8_000) { ready.await() }
            output.writeUTF(localId)
            output.writeUTF(token)
            output.writeUTF(pin)
            output.flush()
            // Review the clipboard format separately from the transport under test.
            val draft = P2pSessionState("INITIAL", "000000", System.currentTimeMillis() + 180_000,
                localDeviceIdShort = "qa", connectionTargetIp = if (lan) host else "192.168.1.20")
            val edit = draft.editSessionInput(input.readUTF(), SessionInput.PASTE)
            check(edit.feedback?.isError == false && edit.state.editorValues == SessionCredentialDraft(token, pin))
            check(edit.state.token == draft.token && edit.state.pin == draft.pin && edit.state.confirmation == null)
            output.writeUTF("draft-reviewed")
            output.flush()
            check(input.readUTF() == "refused")
            check(prompts.get() == 2 && incoming.isEmpty() && received.isEmpty())
            check(!TrustedPeerStore.isTrusted(context, pcId))
            approve.set(true)
            output.writeUTF("retry")
            output.flush()

            check(input.readUTF() == "published")
            check(prompts.get() == 3 && TrustedPeerStore.isTrusted(context, pcId))
            check(incoming.size == 3 && received.isEmpty())
            val direct = incoming[0] as DecodedChatPayload.User
            check(direct.scope == ChatMessageScope.DIRECT && direct.text == "a".repeat(1995) + "á\r\n😃")
            val channel = incoming[1] as DecodedChatPayload.User
            check(channel.scope == ChatMessageScope.GLOBAL_LAN && channel.text == "Canal desde PC 🌍")
            val pcOffer = (incoming[2] as DecodedChatPayload.FileOffer).offer
            check(pcOffer.senderId == pcId && pcOffer.fileName == "Medición PC.bin" && pcOffer.fileSizeBytes == 131_073L)
            val label = "Android QA"
            val peer = FileTransfer.probePeer(host, localId, label, 39893).getOrThrow()
            check(peer.peerId == pcId && peer.sessionActive && peer.globalLanJoined)
            suspend fun confirm() = FileTransfer.announcePresence(
                context, host, token, pin, localId, label, 39893, pcId
            ).getOrThrow()
            confirm()
            suspend fun send(raw: String, id: String = TransferSecurity.randomNonce(32)) {
                FileTransfer.sendMessage(context, host, token, pin, localId, label, raw, 39893, pcId, id).getOrThrow()
            }
            val messageId = TransferSecurity.randomNonce(32)
            repeat(2) { send(ChatMessageScopeCodec.encodeForTransport("Recibido 👋\nLínea 2", ChatMessageScope.DIRECT), messageId) }
            send(ChatMessageScopeCodec.encodeForTransport("Canal desde Android 🌍", ChatMessageScope.GLOBAL_LAN))
            val localFile = File(root, "Medición Android.bin").apply {
                writeBytes(ByteArray(131_075) { (it * 13).toByte() })
            }
            val offer = ChannelFileOffer(
                "android-offer", localFile.name, localFile.length(), localId, label, null, null, System.currentTimeMillis()
            )
            send(ChatMessageScopeCodec.encodeChannelFileOffer(offer))
            send(ChatMessageScopeCodec.encodeChannelFileRequest(ChannelFileRequest(pcOffer.id, localId, label, null)))
            output.writeUTF("requested")
            output.flush()
            check(input.readUTF() == "downloaded")
            val request = (incoming[3] as DecodedChatPayload.FileRequest).request
            check(request.offerId == offer.id && request.requesterId == pcId)
            check(received.single().name == pcOffer.fileName)
            check(received.single().readBytes().contentEquals(ByteArray(131_073) { (it * 17).toByte() }))
            val attempt = TransferSecurity.randomNonce(32)
            repeat(2) {
                FileTransfer.sendFile(
                    context, Uri.fromFile(localFile), localFile.name, host, token, pin, localId, label, 39893,
                    onProgress = { _, _ -> }, expectedPeerId = pcId, transferId = attempt
                ).getOrThrow()
            }
            confirm()
            check(prompts.get() == 3 && incoming.size == 4 && failures.isEmpty())
            output.writeUTF("confirmed")
            output.flush()
            check(input.readUTF() == "done")
        } finally {
            receiver.cancelAndJoin()
        }
    }
}
