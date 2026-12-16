package com.example.wifidrop.pc

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Real WDRP through ADB by default. A separate explicit opt-in allows a pair on a private subnet. */
class SessionEmulatorSocketTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun chatChannelAndFilesSurviveRefusalRetryAndReconfirmation() {
        val usb = System.getenv("QETARA_SESSION_EMULATOR_QA") == "1"
        val lan = System.getenv("QETARA_SESSION_LAN_QA") == "1"
        assumeTrue("Requires the isolated Android session fixture", usb || lan)
        check(usb != lan) { "Select only one session transport" }
        val loopback = InetAddress.getByName("127.0.0.1")
        val bind = if (lan) sessionLanAddress(System.getenv("QETARA_SESSION_PC_HOST")) else loopback
        val target = if (lan) sessionLanAddress(System.getenv("QETARA_SESSION_ANDROID_HOST")) else loopback
        if (lan) {
            val adapter = checkNotNull(NetworkInterface.getByInetAddress(bind))
            check(adapter.isUp && !adapter.isLoopback && !adapter.isPointToPoint && !adapter.isVirtual)
            check(NetworkInterface.getByInetAddress(target) == null)
            val bits = adapter.interfaceAddresses.single { it.address == bind }.networkPrefixLength.toInt()
            require(onSessionTestSubnet(bind, target, bits)) { "Expected two hosts on the same private subnet" }
        }
        val pcId = UUID.randomUUID().toString()
        val identity = DesktopIdentityStore.getOrCreateNoiseIdentity(temporary.newFolder("identity"))
        Socket(loopback, 39891).use { pc ->
            pc.soTimeout = 60_000
            val input = DataInputStream(pc.getInputStream())
            val output = DataOutputStream(pc.getOutputStream())
            fun signal(value: String) { output.writeUTF(value); output.flush() }
            signal(if (lan) "qetara-test-session-lan-v1" else "qetara-test-session-v2")
            if (lan) {
                output.write(target.address)
                output.write(bind.address)
            }
            signal(pcId)
            val androidId = input.readUTF()
            val token = input.readUTF()
            val pin = input.readUTF()
            signal(desktopConnectionSessionDetails(if (lan) bind.hostAddress else "192.168.1.20", "8988", token, pin))
            assertEquals("draft-reviewed", input.readUTF())
            println("PASS desktop session copy prepared and checked on Android without applying")
            val config = SenderConfig(token, pin, target.hostAddress, 39892, pcId, "Windows QA", 1, identity)
            val inbox = CopyOnWriteArrayList<DesktopChatEntry>()
            val received = CopyOnWriteArrayList<File>()
            val startup = CountDownLatch(1)
            val failure = AtomicReference<Throwable?>()
            val server = PcReceiverServer(
                ReceiverConfig(token, pin, temporary.newFolder("inbox"), 39893, config.clientLabel, 180_000, false, pcId, bind),
                identity, isGlobalLanJoined = { true }, onReady = { startup.countDown() },
                onMessageReceived = { inbox.add(it) }, onFileReceived = { file, _ -> received.add(file) },
                onTransferError = { failure.compareAndSet(null, it) }
            )
            val worker = thread(isDaemon = true, name = "qetara-session-test") {
                runCatching { server.runBlocking() }.onFailure {
                    failure.compareAndSet(null, it)
                    startup.countDown()
                }
            }
            try {
                check(startup.await(5, TimeUnit.SECONDS))
                failure.get()?.let { throw it }
                fun checkPeer() {
                    val peer = checkNotNull(probeDesktopLanPeer(config.targetHost, config.port, pcId, config.clientLabel))
                    check(peer.id == androidId && peer.sessionActive && peer.globalLanJoined)
                }
                checkPeer()
                val source = temporary.newFile("Medición PC.bin").apply {
                    writeBytes(ByteArray(131_073) { (it * 17).toByte() })
                }
                val text = "a".repeat(1995) + "á\r\n😃"
                assertEquals(2000, text.length)
                val declaration = UUID.randomUUID().toString()
                val transfer = UUID.randomUUID().toString()
                fun direct() = sendMessageToPeer(text, DesktopChatScope.DIRECT, config, declaration)
                fun share() = sendFileToPeer(source, config, attemptId = transfer)
                fun channel(payload: String) = sendMessageToPeer(payload, DesktopChatScope.GLOBAL_LAN, config)
                listOf(assertFails { direct() }, assertFails { share() }).forEach { error ->
                    assertTrue(error.message.orEmpty().contains("confirmacion_host_requerida"), error.toString())
                    assertTrue(actionableDesktopError(error).contains(desktopCopy("huella", "fingerprint")))
                }
                signal("refused")
                assertEquals("retry", input.readUTF())
                repeat(2) { direct() }
                channel("Canal desde PC 🌍")
                val offer = DesktopChannelFileOffer(
                    "windows-offer", source.name, source.length(), pcId, config.clientLabel, null, System.currentTimeMillis()
                )
                channel(encodeDesktopChannelFileOffer(offer))
                signal("published")
                assertEquals("requested", input.readUTF())
                assertEquals(4, inbox.size)
                check(inbox.all { it.peerId == androidId })
                assertEquals(DesktopChatScope.DIRECT, inbox.first().scope)
                assertEquals("Recibido 👋\nLínea 2", inbox.first().message)
                check(inbox.drop(1).all { it.scope == DesktopChatScope.GLOBAL_LAN })
                assertEquals("Canal desde Android 🌍", inbox[1].message)
                val androidOffer = checkNotNull(decodeDesktopChannelFileOffer(inbox[2].message))
                assertEquals(androidId, androidOffer.senderId)
                assertEquals("Medición Android.bin", androidOffer.fileName)
                assertEquals(131_075L, androidOffer.fileSizeBytes)
                val request = checkNotNull(decodeDesktopChannelFileRequest(inbox[3].message))
                check(request.offerId == offer.id && request.requesterId == androidId && received.isEmpty())
                channel(encodeDesktopChannelFileRequest(DesktopChannelFileRequest(androidOffer.id, pcId, config.clientLabel, null)))
                repeat(2) { share() }
                signal("downloaded")
                assertEquals("confirmed", input.readUTF())
                assertEquals(androidOffer.fileName, received.single().name)
                check(received.single().readBytes().contentEquals(ByteArray(131_075) { (it * 13).toByte() }))
                failure.get()?.let { throw it }
                checkPeer()
                signal("done")
                println(if (lan) "TRANSPORT LAN_TCP" else "TRANSPORT ADB_FORWARDED")
                println("PASS Android <-> Windows WDRP session, first refusals, explicit approvals and confirmation after files")
                println("PASS Direct chat at 2000, Channel, file offers, requests, byte-for-byte files, no duplicate receipts")
            } finally {
                server.stop()
                worker.join(4000)
                check(!worker.isAlive)
            }
        }
    }
}

internal fun sessionLanAddress(raw: String?): InetAddress {
    val parts = requireNotNull(raw).split('.')
    require(parts.size == 4)
    val bytes = ByteArray(4) { index ->
        val octet = parts[index].toInt()
        require(octet in 0..255 && octet.toString() == parts[index])
        octet.toByte()
    }
    return InetAddress.getByAddress(bytes).also { require(it.isSiteLocalAddress) }
}

internal fun onSessionTestSubnet(bind: InetAddress, target: InetAddress, bits: Int): Boolean {
    if (bits !in 8..30 || bind == target || bind.address.size != 4 || target.address.size != 4) return false
    if (!bind.isSiteLocalAddress || !target.isSiteLocalAddress) return false
    fun number(ip: InetAddress) = java.nio.ByteBuffer.wrap(ip.address).int
    val hostMask = -1 ushr bits
    val host = number(target) and hostMask
    return host != 0 && host != hostMask &&
        (number(bind) ushr (32 - bits)) == (number(target) ushr (32 - bits))
}
