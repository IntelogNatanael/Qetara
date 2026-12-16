package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.Colors
import androidx.compose.material.Checkbox
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.wifidrop.protocol.requireValidTransportMessage
import com.example.wifidrop.protocol.ReceivedMessageReceipts
import com.example.wifidrop.protocol.CompletedTransferReceipts
import com.example.wifidrop.protocol.requireReceiveCapacity
import com.example.wifidrop.protocol.randomToken
import com.example.wifidrop.protocol.randomPin
import com.example.wifidrop.protocol.PACKET_SECURE_CREDENTIALS_REQUEST
import com.example.wifidrop.protocol.requireValidFileChunk
import com.example.wifidrop.protocol.requireValidFileHash
import com.example.wifidrop.protocol.requireValidResumeOffset
import com.example.wifidrop.protocol.digestMatches
import com.example.wifidrop.protocol.DEFAULT_PORT
import com.example.wifidrop.protocol.MAX_SECURE_FILE_CHUNK_BYTES
import com.example.wifidrop.protocol.MAX_SECURE_FRAME_BYTES
import com.example.wifidrop.protocol.NOISE_HANDSHAKE_MAX_FRAME
import com.example.wifidrop.protocol.NOISE_PROLOGUE_PREFIX
import com.example.wifidrop.protocol.NOISE_PROTOCOL_WITH_PSK
import com.example.wifidrop.protocol.PACKET_CHALLENGE
import com.example.wifidrop.protocol.PACKET_CREDENTIALS_REQUEST
import com.example.wifidrop.protocol.PACKET_CREDENTIALS_RESPONSE
import com.example.wifidrop.protocol.PACKET_DISCOVERY_REQUEST
import com.example.wifidrop.protocol.PACKET_DISCOVERY_RESPONSE
import com.example.wifidrop.protocol.PACKET_FILE
import com.example.wifidrop.protocol.PACKET_HELLO
import com.example.wifidrop.protocol.PACKET_MESSAGE
import com.example.wifidrop.protocol.PACKET_RESULT
import com.example.wifidrop.protocol.PROTOCOL_MAGIC
import com.example.wifidrop.protocol.PROTOCOL_VERSION
import com.example.wifidrop.protocol.SECURE_FRAME_FILE_CHUNK
import com.example.wifidrop.protocol.SECURE_FRAME_FILE_DONE
import com.example.wifidrop.protocol.SECURE_FRAME_FILE_META
import com.example.wifidrop.protocol.SECURE_FRAME_FILE_RESUME
import com.example.wifidrop.protocol.SECURE_FRAME_HELLO
import com.example.wifidrop.protocol.SECURE_FRAME_MESSAGE
import com.example.wifidrop.protocol.SECURE_FRAME_RESULT
import com.example.wifidrop.protocol.computeDigest
import com.example.wifidrop.protocol.isSha256Hex
import com.example.wifidrop.protocol.normalizePin
import com.example.wifidrop.protocol.normalizeToken
import com.example.wifidrop.protocol.randomNonce
import com.example.wifidrop.protocol.requireValidPin
import com.example.wifidrop.protocol.requireValidMessage
import com.example.wifidrop.protocol.requireValidToken
import com.example.wifidrop.protocol.sanitizeClientId
import com.example.wifidrop.protocol.sanitizeFileName
import com.example.wifidrop.protocol.sanitizePeerLabel
import com.example.wifidrop.protocol.toHexLower
import kr.jclab.noise.protocol.CipherState
import kr.jclab.noise.protocol.HandshakeState
import kr.jclab.noise.protocol.Noise
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URI
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.crypto.BadPaddingException
import javax.crypto.ShortBufferException
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.system.exitProcess

private val uiLogTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val qetaraPanelShape = RoundedCornerShape(12.dp)
internal val qetaraInk = Color(0xFF102A43)
private val qetaraInkDeep = Color(0xFF071827)
internal val qetaraCanvas = Color(0xFFF4F6F5)
internal val qetaraCanvasElevated = Color.White
internal val qetaraTeal = Color(0xFF0A6B77)
internal val qetaraMist = Color(0xFFEAF4F3)
internal val qetaraLine = Color(0xFFDDE5E5)
internal val qetaraMuted = Color(0xFF536672)
private const val DEVELOPER_GITHUB_URL = "https://github.com/IntelogNatanael"
internal val qetaraDesktopColors: Colors = lightColors(
    primary = qetaraTeal,
    primaryVariant = qetaraInkDeep,
    secondary = qetaraTeal,
    background = qetaraCanvas,
    surface = qetaraCanvasElevated,
    error = Color(0xFFB3261E),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = qetaraInk,
    onSurface = qetaraInk,
    onError = Color.White
)
private val qetaraPanelBorder = qetaraLine
private val qetaraSubtleSurface = qetaraMist

private data class CliArgs(
    val token: String?,
    val pin: String?,
    val outputDir: File,
    val port: Int,
    val deviceLabel: String,
    val sessionMinutes: Long,
    val allowCredentialsShare: Boolean,
    val interactive: Boolean,
    val disableReceiver: Boolean,
    val sendHost: String?,
    val sendFilePath: String?,
    val retries: Int,
    val selfTest: Boolean,
    val help: Boolean,
    val gui: Boolean,
    val explicitFlags: Set<String> = emptySet()
)

internal data class ReceiverConfig(
    val token: String,
    val pin: String,
    val outputDir: File,
    val port: Int,
    val deviceLabel: String,
    val sessionDurationMs: Long,
    val allowCredentialsShare: Boolean,
    val localPeerId: String,
    val bindAddress: InetAddress? = null
)

internal data class SenderConfig(
    val token: String,
    val pin: String,
    val targetHost: String,
    val port: Int,
    val clientId: String,
    val clientLabel: String,
    val retries: Int,
    val localNoiseIdentity: NoiseStaticIdentity
)

private data class Envelope(
    val packetType: Int,
    val clientId: String,
    val clientLabel: String,
    val clientNonce: String
)

internal data class NoiseStaticIdentity(
    val privateKey: ByteArray,
    val publicKey: ByteArray
)

internal enum class DesktopTaskPhase {
    IDLE,
    STARTING,
    RUNNING,
    STOPPING,
    ERROR
}

private data class DesktopLogEntry(
    val timestamp: String,
    val level: String,
    val message: String,
    val isError: Boolean
)

internal data class LocalNetworkEndpoint(
    val label: String,
    val address: String,
    val priority: Int
)

internal data class DesktopLanPeer(
    val id: String,
    val label: String,
    val ip: String,
    val sessionActive: Boolean,
    val trustedByHost: Boolean,
    val globalLanJoined: Boolean,
    val lastSeenAtMs: Long
)

private data class DesktopDiscoveryPayload(
    val peerId: String,
    val peerLabel: String,
    val sessionActive: Boolean,
    val trustedByHost: Boolean,
    val globalLanJoined: Boolean
)

internal enum class DesktopChatScope {
    DIRECT,
    GLOBAL_LAN
}

internal enum class DesktopChatDirection {
    INCOMING,
    OUTGOING
}

internal data class DesktopChatEntry(
    val timestamp: String,
    val scope: DesktopChatScope,
    val direction: DesktopChatDirection,
    val peerLabel: String,
    val peerAddress: String,
    val message: String,
    val isError: Boolean = false,
    val peerId: String? = null
) {
    // Stable across insertions, even for identical messages in the same second.
    val rowKey = Any()
}

internal data class DesktopChannelFileOffer(
    val id: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val senderId: String,
    val senderLabel: String,
    val senderIp: String?,
    val createdAtMs: Long
)

internal data class DesktopChannelFileRequest(
    val offerId: String,
    val requesterId: String,
    val requesterLabel: String,
    val requesterIp: String?
)

private data class DesktopLocalChannelFileOffer(
    val offer: DesktopChannelFileOffer,
    val file: File
)

internal object DesktopIdentityStore {
    private const val DEVICE_ID_FILE = "device_id.txt"
    private const val NOISE_PRIVATE_FILE = "noise_private.b64"
    private const val NOISE_PUBLIC_FILE = "noise_public.b64"

    fun getOrCreateDeviceId(stateDir: File): String {
        val file = File(stateDir, DEVICE_ID_FILE)
        if (file.exists()) {
            val stored = file.readText(Charsets.UTF_8).trim()
            if (stored.isNotBlank()) return stored
        }
        val generated = UUID.randomUUID().toString()
        file.writeText(generated, Charsets.UTF_8)
        return generated
    }

    fun getOrCreateNoiseIdentity(stateDir: File): NoiseStaticIdentity {
        val privateFile = File(stateDir, NOISE_PRIVATE_FILE)
        val publicFile = File(stateDir, NOISE_PUBLIC_FILE)

        if (privateFile.exists() && publicFile.exists()) {
            val decoded = decodeIdentity(
                privateB64 = privateFile.readText(Charsets.UTF_8).trim(),
                publicB64 = publicFile.readText(Charsets.UTF_8).trim()
            )
            if (decoded != null) return decoded
        }

        val dh = Noise.createDH("25519")
        dh.generateKeyPair()
        val privateKey = ByteArray(dh.privateKeyLength)
        val publicKey = ByteArray(dh.publicKeyLength)
        dh.getPrivateKey(privateKey, 0)
        dh.getPublicKey(publicKey, 0)
        dh.destroy()

        privateFile.writeText(Base64.getEncoder().encodeToString(privateKey), Charsets.UTF_8)
        publicFile.writeText(Base64.getEncoder().encodeToString(publicKey), Charsets.UTF_8)

        return NoiseStaticIdentity(privateKey = privateKey, publicKey = publicKey)
    }

    private fun decodeIdentity(privateB64: String, publicB64: String): NoiseStaticIdentity? {
        return try {
            val privateKey = Base64.getDecoder().decode(privateB64)
            val publicKey = Base64.getDecoder().decode(publicB64)
            if (privateKey.size != 32 || publicKey.size != 32) {
                null
            } else {
                NoiseStaticIdentity(privateKey = privateKey, publicKey = publicKey)
            }
        } catch (_: Exception) {
            null
        }
    }
}

internal class PcReceiverServer(
    private val config: ReceiverConfig,
    private val localNoiseIdentity: NoiseStaticIdentity,
    private val isGlobalLanJoined: () -> Boolean = { false },
    private val onMessageReceived: (DesktopChatEntry) -> Unit = {},
    private val onReady: (Long) -> Unit = {},
    private val onFileProgress: (String, Long, Long, String) -> Unit = { _, _, _, _ -> },
    private val onFileReceived: (File, String) -> Unit = { _, _ -> },
    private val onTransferError: (Throwable) -> Unit = {}
) {
    private val expiresAtMs = System.currentTimeMillis() + config.sessionDurationMs
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val clientSlots = java.util.concurrent.Semaphore(4)
    private val fileReceiveLock = Any()
    private val completedTransfers = CompletedTransferReceipts(config.outputDir)
    private val messageReceipts = ReceivedMessageReceipts(config.outputDir)
    private val workers = java.util.concurrent.ThreadPoolExecutor(
        4, 4, 0L, TimeUnit.MILLISECONDS, java.util.concurrent.ArrayBlockingQueue(16),
        java.util.concurrent.ThreadFactory { runnable -> Thread(runnable, "qetara-incoming").apply { isDaemon = true } }
    )
    private val running = AtomicBoolean(true)
    @Volatile private var serverSocket: ServerSocket? = null

    fun runBlocking() {
        try {
            if (!running.get()) return
            check(config.outputDir.isDirectory || config.outputDir.mkdirs()) { "No se pudo crear la carpeta de destino." }
            ServerSocket().use { server ->
                serverSocket = server
                if (!running.get()) return
                server.reuseAddress = true
                server.bind(InetSocketAddress(config.bindAddress, config.port))
                server.soTimeout = 1_000
                if (!running.get()) return
                println("Qetara recibe en puerto " + config.port + ". Destino: " + config.outputDir.absolutePath)
                onReady(expiresAtMs)
                while (running.get()) {
                    if (System.currentTimeMillis() >= expiresAtMs) break
                    try {
                        val socket = server.accept()
                        if (!running.get()) { socket.close(); break }
                        configureSocket(socket)
                        socket.soTimeout = 10_000
                        // Bound admission, including queued clients: their read timeout starts only
                        // once a worker runs, so a worker pool alone does not bound idle sockets.
                        if (!clientSlots.tryAcquire()) {
                            socket.close()
                            continue
                        }
                        clients.add(socket)
                        try {
                            workers.execute {
                                try { socket.use(::handleClient) }
                                finally { clients.remove(socket); clientSlots.release() }
                            }
                        } catch (_: java.util.concurrent.RejectedExecutionException) {
                            clients.remove(socket)
                            clientSlots.release()
                            socket.close()
                        }
                    } catch (_: SocketTimeoutException) {
                        // The short accept timeout lets session expiry and stop requests take effect.
                    } catch (error: SocketException) {
                        if (running.get()) throw error
                    }
                }
            }
        } finally {
            stop()
            // Only the listener thread waits here. Keep file handles and receipt writes
            // from overlapping a second receiver using the same folder.
            workers.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS)
        }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        clients.forEach { runCatching { it.close() } }
        workers.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        val remoteIp = socket.inetAddress?.hostAddress ?: "desconocido"
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
        val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))

        try {
            val envelope = readEnvelope(input)
            if (System.currentTimeMillis() >= expiresAtMs) {
                writeResultPacket(output, false, "sesion_expirada")
                return
            }
            when (envelope.packetType) {
                PACKET_DISCOVERY_REQUEST -> {
                    writeDiscoveryResponsePacket(
                        output = output,
                        peerId = config.localPeerId,
                        peerLabel = sanitizePeerLabel(config.deviceLabel),
                        sessionActive = true,
                        trustedByHost = false,
                        globalLanJoined = isGlobalLanJoined()
                    )
                }

                PACKET_CREDENTIALS_REQUEST -> {
                    writeResultPacket(output, false, "secure_credentials_required")
                }
                PACKET_SECURE_CREDENTIALS_REQUEST -> {
                    writeResultPacket(output, false, "emparejamiento_manual_requerido")
                }

                PACKET_HELLO,
                PACKET_FILE,
                PACKET_MESSAGE -> {
                    val purpose = when (envelope.packetType) {
                        PACKET_HELLO -> "HELLO"
                        PACKET_FILE -> "FILE"
                        else -> "MESSAGE"
                    }
                    val serverNonce = randomNonce()
                    val expiresAt = expiresAtMs
                    writeChallengePacket(output, serverNonce, expiresAt)

                    val responseDigest = input.readUTF().lowercase()
                    val expectedDigest = computeDigest(
                        purpose = purpose,
                        clientNonce = envelope.clientNonce,
                        serverNonce = serverNonce,
                        clientId = envelope.clientId,
                        tokenOrBlank = config.token,
                        pin = config.pin
                    )
                    if (!digestMatches(responseDigest, expectedDigest)) {
                        writeResultPacket(output, false, "auth_invalida")
                        throw SecurityException("autenticación inválida de ${envelope.clientLabel} ($remoteIp)")
                    }

                    socket.soTimeout = 120_000
                    establishSecureChannel(
                        input = input,
                        output = output,
                        initiator = false,
                        token = config.token,
                        pin = config.pin,
                        purpose = purpose,
                        localIdentity = localNoiseIdentity
                    ).use { channel ->
                        when (envelope.packetType) {
                            PACKET_HELLO -> {
                                val frame = channel.readFrameInput()
                                val type = frame.readInt()
                                require(type == SECURE_FRAME_HELLO) { "frame HELLO inválido" }
                                frame.readLong()
                                writeSecureResult(channel, true, "hello_ok")
                                println("HELLO de ${envelope.clientLabel} @ $remoteIp")
                            }

                            PACKET_FILE -> {
                                val saved = try {
                                    synchronized(fileReceiveLock) {
                                        receiveEncryptedFilePayload(
                                            channel = channel,
                                            receiveDir = config.outputDir,
                                            remoteIp = remoteIp,
                                            remoteLabel = envelope.clientLabel,
                                            remotePeerId = envelope.clientId,
                                            attemptId = envelope.clientNonce
                                        )
                                    }
                                } catch (e: Exception) {
                                    if (running.get()) onTransferError(e)
                                    runCatching { writeSecureResult(channel, false, e.message ?: "file_error") }
                                    throw e
                                }
                                // The verified copy is already published. A lost ACK cannot turn it into a failed receipt.
                                writeSecureResult(channel, true, "saved:${saved.name}")
                            }

                            PACKET_MESSAGE -> {
                                try {
                                    val frame = channel.readFrameInput()
                                    val type = frame.readInt()
                                    require(type == SECURE_FRAME_MESSAGE) { "frame MESSAGE inválido" }
                                    frame.readLong()
                                    val (scope, message) = decodeDesktopChatPayload(frame.readUTF())
                                    if (scope == DesktopChatScope.GLOBAL_LAN && !isGlobalLanJoined()) {
                                        writeSecureResult(channel, false, "canal_no_unido")
                                        return
                                    }
                                    decodeDesktopChannelFileOffer(message)?.let { offer ->
                                        require(offer.senderId == envelope.clientId) { "origen_archivo_invalido" }
                                    }
                                    decodeDesktopChannelFileRequest(message)?.let { request ->
                                        require(request.requesterId == envelope.clientId) { "solicitante_archivo_invalido" }
                                    }
                                    val delivered = messageReceipts.deliverOnce(envelope.clientId, envelope.clientNonce, message) {
                                        onMessageReceived(
                                            DesktopChatEntry(
                                                timestamp = LocalTime.now().format(uiLogTimeFormatter),
                                                scope = scope,
                                                direction = DesktopChatDirection.INCOMING,
                                                peerLabel = envelope.clientLabel,
                                                peerAddress = remoteIp,
                                                message = message,
                                                peerId = envelope.clientId
                                            )
                                        )
                                    }
                                    if (delivered) println("Mensaje de ${envelope.clientLabel} @ $remoteIp")
                                    writeSecureResult(channel, true, "message_ok")
                                } catch (e: Exception) {
                                    writeSecureResult(channel, false, e.message ?: "message_error")
                                    throw e
                                }
                            }
                        }
                    }
                }

                else -> {
                    writeResultPacket(output, false, "tipo de paquete no soportado")
                }
            }
        } catch (e: Exception) {
            System.err.println("Cliente $remoteIp: ${e.message ?: e::class.java.simpleName}")
        } finally {
            try {
                output.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun receiveEncryptedFilePayload(
        channel: SecureChannel,
        receiveDir: File,
        remoteIp: String,
        remoteLabel: String,
        remotePeerId: String,
        attemptId: String
    ): File {
        val metaFrame = channel.readFrameInput()
        val metaType = metaFrame.readInt()
        require(metaType == SECURE_FRAME_FILE_META) { "frame FILE_META inválido" }

        val incomingName = sanitizeFileName(metaFrame.readUTF())
        val total = metaFrame.readLong()
        require(total >= 0L) { "tamaño inválido para archivo" }
        val expectedHash = requireValidFileHash(metaFrame.readUTF())
        completedTransfers.find(remotePeerId, attemptId, incomingName, total, expectedHash, ::checkReceiveActive)?.let { saved ->
            writeResumeOffset(channel, total)
            require(channel.readFrameInput().readInt() == SECURE_FRAME_FILE_DONE) { "Confirmación de reintento inválida" }
            return saved
        }

        val partialDir = File(receiveDir, ".partial").apply { mkdirs() }
        val partial = partialFileFor(partialDir, incomingName, total, expectedHash)
        if (partial.exists() && partial.length() > total) {
            partial.delete()
        }

        var received = if (partial.exists()) partial.length().coerceIn(0L, total) else 0L
        requireReceiveCapacity(total, received, receiveDir.usableSpace)
        writeResumeOffset(channel, received)

        var lastPercent = -1
        logProgress(incomingName, received, total, remoteLabel, remoteIp)

        FileOutputStream(partial, received > 0L).use { fos ->
            val out = BufferedOutputStream(fos)
            while (true) {
                checkReceiveActive()
                val frame = channel.readFrameInput()
                when (frame.readInt()) {
                    SECURE_FRAME_FILE_CHUNK -> {
                        val chunkLen = requireValidFileChunk(total, received, frame.readInt())
                        if (chunkLen > 0) {
                            val chunk = ByteArray(chunkLen)
                            frame.readFully(chunk)
                            out.write(chunk, 0, chunkLen)
                            received += chunkLen
                        }
                        if (total > 0) {
                            val percent = ((received * 100) / total).toInt()
                            if (percent != lastPercent && percent % 5 == 0) {
                                lastPercent = percent
                                logProgress(incomingName, received, total, remoteLabel, remoteIp)
                            }
                        }
                    }

                    SECURE_FRAME_FILE_DONE -> break
                    else -> throw EOFException("frame inesperado durante archivo")
                }
            }
            out.flush()
        }

        if (received != total) {
            throw EOFException("transferencia incompleta para $incomingName: $received/$total")
        }

        val actualHash = com.example.wifidrop.protocol.sha256File(partial, ::checkReceiveActive)
        if (actualHash != expectedHash) {
            partial.delete()
            throw SecurityException("integridad SHA-256 inválida para $incomingName")
        }

        val target = completedTransfers.publishVerified(
            partial, remotePeerId, attemptId, incomingName, total, expectedHash, ::checkReceiveActive
        )
        println("Archivo recibido: ${target.absolutePath}")
        onFileReceived(target, remoteLabel)
        return target
    }

    private fun checkReceiveActive() {
        if (!running.get() || System.currentTimeMillis() >= expiresAtMs) {
            throw java.util.concurrent.CancellationException("La recepción se detuvo antes de publicar el archivo")
        }
    }

    private fun logProgress(
        fileName: String,
        received: Long,
        total: Long,
        remoteLabel: String,
        remoteIp: String
    ) {
        onFileProgress(fileName, received, total, remoteLabel)
        val pct = if (total > 0) ((received.toDouble() * 100) / total).toInt() else 100
        val line = "[$remoteLabel@$remoteIp] $fileName: $pct% (${formatBytes(received)}/${formatBytes(total)})"
        println(line)
    }
}

internal fun sendFileToPeer(
    file: File,
    config: SenderConfig,
    cancellation: DesktopTransferCancellation = DesktopTransferCancellation(),
    attemptId: String = randomNonce(),
    onProgress: (Long, Long) -> Unit = { _, _ -> }
): String {
    require(file.exists() && file.isFile) { "Archivo no valido: ${file.absolutePath}" }
    val safeName = sanitizeFileName(file.name)
    val total = file.length()
    cancellation.throwIfCancelled()
    val fileHash = sha256OfFile(file, cancellation)
    val clientNonce = attemptId
    var lastPercent = -1

    withRetry(attempts = config.retries.coerceAtLeast(1)) {
        cancellation.throwIfCancelled()
        Socket().use { socket ->
            cancellation.attach(socket)
            configureSocket(socket)
            socket.connect(InetSocketAddress(config.targetHost, config.port), 10_000)
            socket.soTimeout = 120_000

            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

            writeClientEnvelope(
                output = output,
                packetType = PACKET_FILE,
                clientId = config.clientId,
                clientLabel = config.clientLabel,
                clientNonce = clientNonce
            )

            val challenge = readChallengeOrFailure(input)
            val digest = computeDigest(
                purpose = "FILE",
                clientNonce = clientNonce,
                serverNonce = challenge.serverNonce,
                clientId = config.clientId,
                tokenOrBlank = config.token,
                pin = config.pin
            )
            output.writeUTF(digest)
            output.flush()

            establishSecureChannel(
                input = input,
                output = output,
                initiator = true,
                token = config.token,
                pin = config.pin,
                purpose = "FILE",
                localIdentity = config.localNoiseIdentity
            ).use { channel ->
                channel.writeFrame { frame ->
                    frame.writeInt(SECURE_FRAME_FILE_META)
                    frame.writeUTF(safeName)
                    frame.writeLong(total)
                    frame.writeUTF(fileHash)
                }

                val resumeOffset = readResumeOffset(channel, total)
                FileInputStream(file).use { fileInput ->
                    if (resumeOffset > 0L) {
                        skipExactly(fileInput, resumeOffset)
                    }
                    var sent = resumeOffset
                    onProgress(sent, total)
                    if (sent < total) logSendProgress(safeName, sent, total, config.targetHost, force = true)

                    val buffer = ByteArray(MAX_SECURE_FILE_CHUNK_BYTES)
                    while (true) {
                        cancellation.throwIfCancelled()
                        val read = fileInput.read(buffer)
                        if (read <= 0) break
                        channel.writeFrame { frame ->
                            frame.writeInt(SECURE_FRAME_FILE_CHUNK)
                            frame.writeInt(read)
                            frame.write(buffer, 0, read)
                        }
                        sent += read
                        if (total > 0L) {
                            val percent = ((sent.toDouble() * 100.0) / total).toInt()
                            if (percent != lastPercent) {
                                onProgress(sent, total)
                                lastPercent = percent
                                if (sent < total) logSendProgress(safeName, sent, total, config.targetHost, force = false)
                            }
                        }
                    }
                }

                channel.writeFrame { frame ->
                    frame.writeInt(SECURE_FRAME_FILE_DONE)
                }
                val (ok, message) = readSecureResult(channel)
                cancellation.throwIfCancelled()
                check(ok) { "Receptor rechazo archivo: $message" }
                logSendProgress(safeName, total, total, config.targetHost, force = true)
            }
        }
    }

    return desktopCopy("Archivo enviado a ${config.targetHost}:${config.port}", "File sent to ${config.targetHost}:${config.port}")
}

internal fun sendMessageToPeer(
    messageRaw: String,
    scope: DesktopChatScope,
    config: SenderConfig,
    messageId: String = randomNonce(),
    cancellation: DesktopTransferCancellation = DesktopTransferCancellation()
): String {
    cancellation.throwIfCancelled()
    val message = encodeDesktopChatPayload(messageRaw, scope)
    val clientNonce = messageId

    withRetry(attempts = config.retries.coerceAtLeast(1)) {
        cancellation.throwIfCancelled()
        Socket().use { socket ->
            cancellation.attach(socket)
            configureSocket(socket)
            socket.connect(InetSocketAddress(config.targetHost, config.port), 10_000)
            socket.soTimeout = 60_000

            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

            writeClientEnvelope(
                output = output,
                packetType = PACKET_MESSAGE,
                clientId = config.clientId,
                clientLabel = config.clientLabel,
                clientNonce = clientNonce
            )

            val challenge = readChallengeOrFailure(input)
            val digest = computeDigest(
                purpose = "MESSAGE",
                clientNonce = clientNonce,
                serverNonce = challenge.serverNonce,
                clientId = config.clientId,
                tokenOrBlank = config.token,
                pin = config.pin
            )
            output.writeUTF(digest)
            output.flush()

            establishSecureChannel(
                input = input,
                output = output,
                initiator = true,
                token = config.token,
                pin = config.pin,
                purpose = "MESSAGE",
                localIdentity = config.localNoiseIdentity
            ).use { channel ->
                cancellation.throwIfCancelled()
                channel.writeFrame { frame ->
                    frame.writeInt(SECURE_FRAME_MESSAGE)
                    frame.writeLong(System.currentTimeMillis())
                    frame.writeUTF(message)
                }
                val (ok, ack) = readSecureResult(channel)
                cancellation.throwIfCancelled()
                check(ok) { "Receptor rechazo mensaje: $ack" }
            }
        }
    }

    return desktopCopy("Mensaje enviado a ${config.targetHost}:${config.port}", "Message sent to ${config.targetHost}:${config.port}")
}

private fun logSendProgress(
    fileName: String,
    sent: Long,
    total: Long,
    host: String,
    force: Boolean
) {
    val pct = if (total > 0) ((sent * 100) / total).toInt() else 100
    if (force || pct in setOf(0, 100) || pct % 5 == 0) {
        println("[SEND->$host] $fileName: $pct% (${formatBytes(sent)}/${formatBytes(total)})")
    }
}

private class SecureChannel(
    private val input: DataInputStream,
    private val output: DataOutputStream,
    private val sender: CipherState,
    private val receiver: CipherState
) : AutoCloseable {
    fun writeFrame(writePayload: (DataOutputStream) -> Unit) {
        val plainOut = ByteArrayOutputStream()
        DataOutputStream(plainOut).use { frame ->
            writePayload(frame)
            frame.flush()
        }

        val plaintext = plainOut.toByteArray()
        require(plaintext.size <= MAX_SECURE_FRAME_BYTES) { "frame seguro demasiado grande" }

        val ciphertext = ByteArray(plaintext.size + sender.macLength)
        val cipherLen = sender.encryptWithAd(null, plaintext, 0, ciphertext, 0, plaintext.size)
        output.writeInt(cipherLen)
        output.write(ciphertext, 0, cipherLen)
        output.flush()
    }

    fun readFrameInput(): DataInputStream {
        val cipherLen = input.readInt()
        require(cipherLen in 0..(MAX_SECURE_FRAME_BYTES + 128)) {
            "frame seguro inválido: $cipherLen"
        }

        val ciphertext = ByteArray(cipherLen)
        input.readFully(ciphertext)

        val plaintext = ByteArray(cipherLen)
        val plainLen = try {
            receiver.decryptWithAd(null, ciphertext, 0, plaintext, 0, cipherLen)
        } catch (e: BadPaddingException) {
            throw SecurityException("MAC Noise inválida", e)
        } catch (e: ShortBufferException) {
            throw SecurityException("frame Noise inválido", e)
        }

        return DataInputStream(ByteArrayInputStream(plaintext, 0, plainLen))
    }

    override fun close() {
        sender.destroy()
        receiver.destroy()
    }
}

fun main(args: Array<String>) {
    val cli = runCatching { parseCliArgs(args) }.getOrElse {
        System.err.println(it.message ?: "Argumentos inválidos")
        printUsage()
        exitProcess(1)
    }
    if (cli.help) {
        printUsage()
        return
    }
    if (cli.gui) {
        runDesktopGui(cli)
        return
    }

    runCatching {
        val token = requireValidToken(cli.token ?: "")
        val pin = requireValidPin(cli.pin ?: "")
        val stateDir = (if (cli.selfTest) File(cli.outputDir, "selftest-state")
            else File(System.getProperty("user.home"), ".qetara-pc")).apply { mkdirs() }
        val localPeerId = DesktopIdentityStore.getOrCreateDeviceId(stateDir)
        val noiseIdentity = DesktopIdentityStore.getOrCreateNoiseIdentity(stateDir)
        if (!cli.selfTest) println("Huella de este equipo: " + desktopIdentityFingerprint(noiseIdentity.publicKey))

        val config = ReceiverConfig(
            token = token,
            pin = pin,
            outputDir = cli.outputDir,
            port = cli.port,
            deviceLabel = sanitizePeerLabel(cli.deviceLabel),
            sessionDurationMs = (cli.sessionMinutes.coerceAtLeast(1L) * 60_000L),
            allowCredentialsShare = cli.allowCredentialsShare,
            localPeerId = localPeerId
        )

        if (cli.selfTest) {
            runLocalE2eSelfTest(
                token = token,
                pin = pin,
                localPeerId = localPeerId,
                localNoiseIdentity = noiseIdentity,
                baseOutputDir = cli.outputDir,
                defaultPort = cli.port
            )
            return@runCatching
        }

        val receiverServer = if (!cli.disableReceiver) {
            PcReceiverServer(config, noiseIdentity)
        } else {
            null
        }
        val receiverThread = receiverServer?.let { server ->
            Thread {
                server.runBlocking()
            }.apply {
                isDaemon = cli.interactive || !cli.sendHost.isNullOrBlank() || cli.selfTest
                name = "wifidrop-receiver"
                start()
            }
        }

        Runtime.getRuntime().addShutdownHook(
            Thread {
                receiverServer?.stop()
            }
        )

        if (!cli.sendHost.isNullOrBlank() || !cli.sendFilePath.isNullOrBlank()) {
            require(!cli.sendHost.isNullOrBlank() && !cli.sendFilePath.isNullOrBlank()) {
                "Usa --send-host y --send-file juntos."
            }
            val senderConfig = SenderConfig(
                token = token,
                pin = pin,
                targetHost = cli.sendHost,
                port = cli.port,
                clientId = localPeerId,
                clientLabel = sanitizePeerLabel(cli.deviceLabel),
                retries = cli.retries,
                localNoiseIdentity = noiseIdentity
            )
            val result = sendFileToPeer(File(cli.sendFilePath), senderConfig)
            println(result)
        }

        if (cli.interactive) {
            runInteractiveShell(
                initialToken = token,
                initialPin = pin,
                initialHost = cli.sendHost,
                defaultPort = cli.port,
                retries = cli.retries,
                clientId = localPeerId,
                clientLabel = sanitizePeerLabel(cli.deviceLabel),
                localNoiseIdentity = noiseIdentity
            )
            receiverServer?.stop()
            receiverThread?.join(2_000)
        } else if (receiverThread != null) {
            receiverThread.join()
        }
    }.onFailure { error ->
        val operation = when {
            cli.selfTest -> "No pude completar la prueba local"
            !cli.sendHost.isNullOrBlank() || !cli.sendFilePath.isNullOrBlank() -> "No pude enviar el archivo"
            else -> "No pude iniciar Qetara"
        }
        val interruptedConnection = error is java.io.EOFException ||
            (error is java.net.SocketException && error !is java.net.ConnectException &&
                error !is java.net.BindException && error !is java.net.NoRouteToHostException)
        val guidance = if (error.message.orEmpty().contains("confirmacion_host_requerida")) {
            " Aprueba este equipo en el teléfono, compara la huella mostrada aquí y vuelve a enviar."
        } else if (interruptedConnection) {
            " Comprueba que el código y el PIN coincidan en ambos equipos y que el receptor siga activo."
        } else ""
        val detail = (error.message ?: error::class.java.simpleName.orEmpty()).trimEnd().trimEnd('.')
        System.err.println("$operation: $detail.$guidance")
        printUsage()
        exitProcess(1)
    }
}

private fun parseCliArgs(args: Array<String>): CliArgs {
    var token: String? = System.getenv("WIFIDROP_TOKEN")
    var pin: String? = System.getenv("WIFIDROP_PIN")
    var outputDir = File(System.getProperty("user.home"), "Downloads/Qetara")
    var port = DEFAULT_PORT
    var deviceLabel = defaultDeviceLabel()
    var sessionMinutes = 120L
    var allowCredentialsShare = false
    var interactive = true
    var disableReceiver = false
    var sendHost: String? = null
    var sendFilePath: String? = null
    var retries = 3
    var selfTest = false
    var help = false
    var gui = args.isEmpty()

    var i = 0
    while (i < args.size) {
        when (val arg = args[i]) {
            "--token" -> token = requireArgValue(args, ++i, arg)
            "--pin" -> pin = requireArgValue(args, ++i, arg)
            "--out" -> outputDir = File(requireArgValue(args, ++i, arg))
            "--port" -> {
                val value = requireArgValue(args, ++i, arg).toIntOrNull()
                    ?: throw IllegalArgumentException("Puerto inválido")
                require(value in 1..65535) { "Puerto fuera de rango" }
                port = value
            }

            "--label" -> deviceLabel = requireArgValue(args, ++i, arg)
            "--session-minutes" -> {
                val value = requireArgValue(args, ++i, arg).toLongOrNull()
                    ?: throw IllegalArgumentException("session-minutes inválido")
                require(value in 1L..1440L) { "session-minutes debe estar entre 1 y 1440" }
                sessionMinutes = value
            }

            "--allow-credentials-share" -> throw IllegalArgumentException("Compartir credenciales por red ya no está disponible en PC. Usa el mismo código y PIN manualmente en ambos equipos.")
            "--interactive" -> interactive = true
            "--no-interactive" -> interactive = false
            "--no-receiver" -> disableReceiver = true
            "--send-host" -> sendHost = requireArgValue(args, ++i, arg)
            "--send-file" -> sendFilePath = requireArgValue(args, ++i, arg)
            "--retries" -> {
                val value = requireArgValue(args, ++i, arg).toIntOrNull()
                    ?: throw IllegalArgumentException("retries inválido")
                require(value in 1..10) { "retries debe estar entre 1 y 10" }
                retries = value
            }
            "--self-test" -> selfTest = true
            "--gui" -> gui = true
            "--no-gui" -> gui = false
            "--help", "-h" -> help = true
            else -> throw IllegalArgumentException("Argumento no reconocido: $arg")
        }
        i++
    }

    return CliArgs(
        token = token,
        pin = pin,
        outputDir = outputDir,
        port = port,
        deviceLabel = deviceLabel,
        sessionMinutes = sessionMinutes,
        allowCredentialsShare = allowCredentialsShare,
        interactive = interactive,
        disableReceiver = disableReceiver,
        sendHost = sendHost,
        sendFilePath = sendFilePath,
        retries = retries,
        selfTest = selfTest,
        help = help,
        gui = gui,
        explicitFlags = args.filter { it.startsWith("--") }.toSet()
    )
}

private fun requireArgValue(args: Array<String>, index: Int, flag: String): String {
    if (index >= args.size) throw IllegalArgumentException("Falta valor para $flag")
    return args[index]
}

private fun printUsage() {
    println(
        """
        Uso:
          .\gradlew.bat :pc:run --args="--token ABCD1234 --pin 123456"
          .\gradlew.bat :pc:run --args="--token ABCD1234 --pin 123456 --send-host 192.168.1.20 --send-file C:\ruta\archivo.zip"
        
        Opciones:
          --token <TOKEN>                  Token de sesión (o env WIFIDROP_TOKEN)
          --pin <PIN6>                     PIN de 6 dígitos (o env WIFIDROP_PIN)
          --out <CARPETA>                  Carpeta destino (default ~/Downloads/Qetara)
          --port <PUERTO>                  Puerto TCP (default 8988)
          --label <NOMBRE>                 Nombre visible del receptor
          --session-minutes <MIN>          Duración real de sesión, 1–1440 minutos (default 120)
          --send-host <IP/HOST>            Envía un archivo al host indicado (PC, Android u otro Qetara)
          --send-file <RUTA_ARCHIVO>       Archivo a enviar en modo one-shot
          --retries <N>                    Reintentos de envío (default 3)
          --gui                            Inicia UI gráfica Compose Desktop (default sin args)
          --no-gui                         Fuerza modo CLI
          --interactive                    CLI interactivo (default activo)
          --no-interactive                 Desactiva CLI interactivo
          --no-receiver                    No levanta servidor receptor local
          --self-test                      Ejecuta pruebas E2E locales (hash + resume)
          --help                           Muestra esta ayuda
        """.trimIndent()
    )
}

private fun defaultDeviceLabel(): String {
    return runCatching {
        InetAddress.getLocalHost().hostName
    }.getOrDefault("PC")
}

private fun detectLocalNetworkEndpoints(): List<LocalNetworkEndpoint> {
    return runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { network ->
                runCatching {
                    network.isUp &&
                        !network.isLoopback
                }.getOrDefault(false)
            }
            .flatMap { network ->
                network.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .filter { address ->
                        address.isSiteLocalAddress && !address.isLoopbackAddress
                    }
                    .map { address ->
                        LocalNetworkEndpoint(
                            label = networkDisplayLabel(network),
                            address = address.hostAddress,
                            priority = networkDisplayPriority(network)
                        )
                    }
            }
            .distinctBy { it.address }
            .sortedWith(compareBy<LocalNetworkEndpoint> { it.priority }.thenBy { it.label }.thenBy { it.address })
    }.getOrDefault(emptyList())
}

private fun networkDisplayPriority(network: NetworkInterface): Int {
    return desktopConnectionInterface(
        network.name, network.displayName, runCatching { network.isVirtual }.getOrDefault(false)
    ).priority
}

private fun networkDisplayLabel(network: NetworkInterface): String {
    return desktopConnectionInterface(
        network.name, network.displayName, runCatching { network.isVirtual }.getOrDefault(false)
    ).label
}

internal fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}

private fun endpointWithPort(address: String, port: Int?): String {
    return port?.let { "$address:$it" } ?: address
}

private fun subnetCandidates(localIpv4: String): List<String> {
    val trimmed = localIpv4.trim()
    val prefix = trimmed.substringBeforeLast(".", "")
    val own = trimmed.substringAfterLast(".", "").toIntOrNull()
    if (prefix.isBlank()) return emptyList()

    return (1..254)
        .asSequence()
        .filter { own == null || it != own }
        .map { "$prefix.$it" }
        .toList()
}

private fun discoverDesktopLanPeers(
    localEndpoints: List<LocalNetworkEndpoint>,
    port: Int,
    clientId: String,
    deviceLabel: String
): DesktopConnectionScanResult {
    val ownAddresses = localEndpoints.map { it.address }.toSet()
    val scanEndpoints = localEndpoints
        .filter { it.priority <= 2 }
        .ifEmpty { localEndpoints.take(1) }
    val candidates = scanEndpoints
        .flatMap { subnetCandidates(it.address) }
        .filterNot { it in ownAddresses }
        .distinct()

    if (candidates.isEmpty()) return DesktopConnectionScanResult(emptyList(), emptySet(), complete = true)

    val poolSize = candidates.size.coerceAtMost(32).coerceAtLeast(1)
    val executor = Executors.newFixedThreadPool(poolSize)
    return try {
        val futures = candidates.map { ip ->
            executor.submit<DesktopLanPeer?> {
                probeDesktopLanPeer(
                    hostAddress = ip,
                    port = port,
                    clientId = clientId,
                    deviceLabel = deviceLabel
                )
            }
        }
        executor.shutdown()
        val complete = executor.awaitTermination(14, TimeUnit.SECONDS)
        val peers = futures
            .mapNotNull { future ->
                if (!future.isDone) {
                    null
                } else {
                    runCatching { future.get() }.getOrNull()
                }
            }
            .distinctBy { it.ip }
            .sortedWith(
                compareByDescending<DesktopLanPeer> { it.globalLanJoined }
                    .thenByDescending { it.trustedByHost }
                    .thenByDescending { it.lastSeenAtMs }
                    .thenBy { it.label }
            )
        DesktopConnectionScanResult(peers, candidates.toSet(), complete)
    } finally {
        executor.shutdownNow()
    }
}

internal fun probeDesktopLanPeer(
    hostAddress: String,
    port: Int,
    clientId: String,
    deviceLabel: String
): DesktopLanPeer? {
    return runCatching {
        val nonce = randomNonce()
        Socket().use { socket ->
            configureSocket(socket)
            socket.connect(InetSocketAddress(hostAddress, port), 450)
            socket.soTimeout = 900

            val output = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

            writeClientEnvelope(
                output = output,
                packetType = PACKET_DISCOVERY_REQUEST,
                clientId = clientId,
                clientLabel = sanitizePeerLabel(deviceLabel),
                clientNonce = nonce
            )
            // The envelope is length-delimited. Keep the return path open across TCP relays.
            output.flush()
            val payload = readDiscoveryResponseOrFailure(input)
            DesktopLanPeer(
                id = payload.peerId,
                label = payload.peerLabel,
                ip = hostAddress,
                sessionActive = payload.sessionActive,
                trustedByHost = payload.trustedByHost,
                globalLanJoined = payload.globalLanJoined,
                lastSeenAtMs = System.currentTimeMillis()
            )
        }
    }.getOrNull()
}

private fun readDiscoveryResponseOrFailure(input: DataInputStream): DesktopDiscoveryPayload {
    val magic = input.readInt()
    require(magic == PROTOCOL_MAGIC) { "respuesta inválida (magic)" }
    val version = input.readInt()
    require(version == PROTOCOL_VERSION) { "respuesta inválida (version)" }

    return when (val packetType = input.readInt()) {
        PACKET_DISCOVERY_RESPONSE -> {
            val peerId = sanitizeClientId(input.readUTF())
            val peerLabel = sanitizePeerLabel(input.readUTF())
            val sessionActive = input.readBoolean()
            val trustedByHost = input.readBoolean()
            val globalLanJoined = try {
                input.readBoolean()
            } catch (_: EOFException) {
                false
            }
            DesktopDiscoveryPayload(
                peerId = peerId,
                peerLabel = peerLabel,
                sessionActive = sessionActive,
                trustedByHost = trustedByHost,
                globalLanJoined = globalLanJoined
            )
        }

        PACKET_RESULT -> {
            val ok = input.readBoolean()
            val message = input.readUTF()
            if (!ok) throw IllegalStateException(message)
            throw IllegalStateException("respuesta inesperada")
        }

        else -> throw IllegalStateException("respuesta inválida (packet=$packetType)")
    }
}

private const val GLOBAL_LAN_CHAT_MARKER = "\u2063QGL\u2063"
private const val TRANSPORT_CHAT_MARKER = "\u2063QCT\u2063"

private fun encodeDesktopChatPayload(messageRaw: String, scope: DesktopChatScope): String {
    val message = requireValidTransportMessage(messageRaw)
    if (message.startsWith(TRANSPORT_CHAT_MARKER)) return message
    return when (scope) {
        DesktopChatScope.DIRECT -> message
        DesktopChatScope.GLOBAL_LAN -> GLOBAL_LAN_CHAT_MARKER + message
    }
}

internal fun decodeDesktopChatPayload(messageRaw: String): Pair<DesktopChatScope, String> {
    val message = requireValidTransportMessage(messageRaw)
    if (message.startsWith(TRANSPORT_CHAT_MARKER)) {
        val payload = message.removePrefix(TRANSPORT_CHAT_MARKER)
        return when (desktopJsonString(payload, "kind")) {
            "user" -> {
                val scope = when (desktopJsonString(payload, "scope")) {
                    "GLOBAL_LAN" -> DesktopChatScope.GLOBAL_LAN
                    "DIRECT", null -> DesktopChatScope.DIRECT
                    else -> throw IllegalArgumentException("canal_directo_no_disponible_en_pc")
                }
                scope to requireValidMessage(desktopJsonString(payload, "text").orEmpty())
            }
            "file_offer" -> {
                requireNotNull(decodeDesktopChannelFileOffer(message)) { "oferta_archivo_invalida" }
                DesktopChatScope.GLOBAL_LAN to message
            }
            "file_request" -> {
                requireNotNull(decodeDesktopChannelFileRequest(message)) { "solicitud_archivo_invalida" }
                DesktopChatScope.GLOBAL_LAN to message
            }
            "roster", "direct_relay", "channel_relay" ->
                throw IllegalArgumentException("relevo_no_disponible_en_pc")
            else -> throw IllegalArgumentException("tipo_mensaje_no_compatible")
        }
    }
    return if (message.startsWith(GLOBAL_LAN_CHAT_MARKER)) {
        DesktopChatScope.GLOBAL_LAN to requireValidMessage(message.removePrefix(GLOBAL_LAN_CHAT_MARKER))
    } else {
        DesktopChatScope.DIRECT to requireValidMessage(message)
    }
}

internal fun encodeDesktopChannelFileOffer(offer: DesktopChannelFileOffer): String {
    return TRANSPORT_CHAT_MARKER + buildDesktopJson(
        "kind" to "file_offer",
        "scope" to "GLOBAL_LAN",
        "offer_id" to offer.id.take(120),
        "file_name" to offer.fileName.take(160),
        "file_size_bytes" to offer.fileSizeBytes,
        "sender_id" to offer.senderId.take(80),
        "sender_label" to offer.senderLabel.take(64),
        "sender_ip" to offer.senderIp.orEmpty().take(64),
        "created_at_ms" to offer.createdAtMs
    )
}

internal fun encodeDesktopChannelFileRequest(request: DesktopChannelFileRequest): String {
    return TRANSPORT_CHAT_MARKER + buildDesktopJson(
        "kind" to "file_request",
        "offer_id" to request.offerId.take(120),
        "requester_id" to request.requesterId.take(80),
        "requester_label" to request.requesterLabel.take(64),
        "requester_ip" to request.requesterIp.orEmpty().take(64)
    )
}

internal fun decodeDesktopChannelFileOffer(messageRaw: String): DesktopChannelFileOffer? {
    val payload = messageRaw.trim().removePrefix(TRANSPORT_CHAT_MARKER)
    if (payload == messageRaw.trim()) return null
    if (desktopJsonString(payload, "kind") != "file_offer") return null
    val offerId = desktopJsonString(payload, "offer_id")?.take(120).orEmpty()
    if (offerId.isBlank() || desktopJsonLong(payload, "file_size_bytes")?.let { it >= 0L } != true || desktopJsonString(payload, "sender_id").isNullOrBlank()) return null
    return DesktopChannelFileOffer(
        id = offerId,
        fileName = sanitizeFileName(desktopJsonString(payload, "file_name").orEmpty()).ifBlank { "archivo" },
        fileSizeBytes = desktopJsonLong(payload, "file_size_bytes") ?: -1L,
        senderId = desktopJsonString(payload, "sender_id")?.take(80).orEmpty(),
        senderLabel = sanitizePeerLabel(desktopJsonString(payload, "sender_label").orEmpty()).ifBlank { "Equipo" },
        senderIp = desktopJsonString(payload, "sender_ip")?.takeIf { it.isNotBlank() }?.take(64),
        createdAtMs = desktopJsonLong(payload, "created_at_ms") ?: System.currentTimeMillis()
    )
}

internal fun decodeDesktopChannelFileRequest(messageRaw: String): DesktopChannelFileRequest? {
    val payload = messageRaw.trim().removePrefix(TRANSPORT_CHAT_MARKER)
    if (payload == messageRaw.trim()) return null
    if (desktopJsonString(payload, "kind") != "file_request") return null
    val offerId = desktopJsonString(payload, "offer_id")?.take(120).orEmpty()
    if (offerId.isBlank() || desktopJsonString(payload, "requester_id").isNullOrBlank()) return null
    return DesktopChannelFileRequest(
        offerId = offerId,
        requesterId = desktopJsonString(payload, "requester_id")?.take(80).orEmpty(),
        requesterLabel = sanitizePeerLabel(desktopJsonString(payload, "requester_label").orEmpty()).ifBlank { "Equipo" },
        requesterIp = desktopJsonString(payload, "requester_ip")?.takeIf { it.isNotBlank() }?.take(64)
    )
}

private fun buildDesktopJson(vararg fields: Pair<String, Any?>): String {
    return fields.joinToString(prefix = "{", postfix = "}") { (key, value) ->
        val encodedValue = when (value) {
            is Number -> value.toString()
            is Boolean -> value.toString()
            else -> "\"${desktopJsonEscape(value?.toString().orEmpty())}\""
        }
        "\"${desktopJsonEscape(key)}\":$encodedValue"
    }
}

private fun desktopJsonString(json: String, key: String): String? {
    val pattern = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    return pattern.find(json)?.groupValues?.getOrNull(1)?.let(::desktopJsonUnescape)
}

private fun desktopJsonLong(json: String, key: String): Long? {
    val pattern = Regex("\"${Regex.escape(key)}\"\\s*:\\s*(-?\\d+)")
    return pattern.find(json)?.groupValues?.getOrNull(1)?.toLongOrNull()
}

private fun desktopJsonEscape(raw: String): String {
    return buildString {
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
}

private fun desktopJsonUnescape(raw: String): String {
    return buildString {
        var index = 0
        while (index < raw.length) {
            val ch = raw[index]
            if (ch == '\\' && index + 1 < raw.length) {
                when (val escaped = raw[index + 1]) {
                    '\\' -> append('\\')
                    '"' -> append('"')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> append(escaped)
                }
                index += 2
            } else {
                append(ch)
                index += 1
            }
        }
    }
}

private fun runDesktopGui(cli: CliArgs) {
    val stateDir = File(System.getProperty("user.home"), ".qetara-pc").apply { mkdirs() }
    val localPeerId = DesktopIdentityStore.getOrCreateDeviceId(stateDir)
    val noiseIdentity = DesktopIdentityStore.getOrCreateNoiseIdentity(stateDir)

    val preferencesFile = File(stateDir, "preferences.properties")
    val savedPreferences = DesktopPreferences.load(preferencesFile)

    application {
        var tokenText by remember { mutableStateOf(normalizeToken(cli.token.orEmpty())) }
        var pinText by remember { mutableStateOf(normalizePin(cli.pin.orEmpty())) }
        var hostText by remember { mutableStateOf(cli.sendHost.orEmpty()) }
        var fileRecipient by remember { mutableStateOf<DesktopLanPeer?>(null) }
        var selectedSendFiles by remember {
            mutableStateOf(cli.sendFilePath?.takeIf { it.isNotBlank() }?.let { listOf(File(it)) }.orEmpty())
        }
        var outputDirText by remember { mutableStateOf(if ("--out" in cli.explicitFlags) cli.outputDir.absolutePath else savedPreferences.outputDirectory.ifBlank { cli.outputDir.absolutePath }) }
        var portText by remember { mutableStateOf((if ("--port" in cli.explicitFlags) cli.port else savedPreferences.port).toString()) }
        var deviceLabelText by remember { mutableStateOf(if ("--label" in cli.explicitFlags) sanitizePeerLabel(cli.deviceLabel) else savedPreferences.deviceLabel.ifBlank { sanitizePeerLabel(cli.deviceLabel) }) }
        var retriesText by remember { mutableStateOf((if ("--retries" in cli.explicitFlags) cli.retries else savedPreferences.retries).toString()) }
        var sessionMinutesText by remember { mutableStateOf((if ("--session-minutes" in cli.explicitFlags) cli.sessionMinutes else savedPreferences.sessionMinutes).toString()) }
        val allowCredentialsShare = false
        var chatDraftText by remember { mutableStateOf("") }
        var chatAttachmentPathText by remember { mutableStateOf("") }
        var openChatScope by remember { mutableStateOf<DesktopChatScope?>(null) }
        var selectedDirectPeer by remember { mutableStateOf<DesktopLanPeer?>(null) }
        val rememberedChatPeers = remember { mutableStateListOf<DesktopLanPeer>() }
        val conversationDrafts = remember { DesktopConversationDrafts() }
        var unreadConversations by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
        var isChatVisible by remember { mutableStateOf(false) }
        var isGlobalLanJoined by remember { mutableStateOf(false) }
        var autoDownloadChannelFiles by remember { mutableStateOf(false) }
        val channelFileOffers = remember { ConcurrentHashMap<String, DesktopLocalChannelFileOffer>() }
        val channelUploads = remember { DesktopTransferSlot() }
        val chatSends = remember { DesktopTransferSlot() }
        val channelRequests = remember { DesktopChannelRequestQueue<DesktopChatEntry>() }
        var channelRequestStatuses by remember { mutableStateOf<Map<DesktopChannelOfferKey, DesktopChannelRequestStatus>>(emptyMap()) }
        var activeChatCancellation by remember { mutableStateOf<DesktopTransferCancellation?>(null) }
        var activeChatScope by remember { mutableStateOf<DesktopChatScope?>(null) }
        var localNetworkEndpoints by remember { mutableStateOf(detectLocalNetworkEndpoints()) }
        var sendingProgress by remember { mutableStateOf<Float?>(null) }
        var receivingProgress by remember { mutableStateOf<Float?>(null) }
        var activeSendCancellation by remember { mutableStateOf<DesktopTransferCancellation?>(null) }
        var notice by remember { mutableStateOf<String?>(null) }
        var receiverGeneration by remember { mutableStateOf(0) }
        var receiverExpiresAt by remember { mutableStateOf<Long?>(null) }
        var sessionRemaining by remember { mutableStateOf("") }
        var showCloseDialog by remember { mutableStateOf(false) }
        val flashController = remember { DesktopFlashController(File(outputDirText)) }
        var showFlash by remember { mutableStateOf(false) }
        val transfers = remember { mutableStateListOf<DesktopTransferEntry>() }
        fun addTransfer(entry: DesktopTransferEntry) {
            transfers.add(entry)
            while (transfers.size > 100) transfers.removeAt(0)
        }


        var receiverPhase by remember { mutableStateOf(DesktopTaskPhase.IDLE) }
        var receiverStatus by remember { mutableStateOf(desktopCopy("Elige una carpeta y activa la recepción.", "Choose a folder and start receiving.")) }
        var sendingPhase by remember { mutableStateOf(DesktopTaskPhase.IDLE) }
        var sendingStatus by remember { mutableStateOf(desktopCopy("Listo para enviar a otro equipo.", "Ready to send to another device.")) }
        var sendingOutcome by remember { mutableStateOf<DesktopSendOutcome?>(null) }
        var messagePhase by remember { mutableStateOf(DesktopTaskPhase.IDLE) }
        var messageStatus by remember { mutableStateOf(desktopCopy("Listo para mensajes cifrados.", "Ready for encrypted messages.")) }
        var lanDiscoveryPhase by remember { mutableStateOf(DesktopTaskPhase.IDLE) }
        var lanDiscoveryStatus by remember { mutableStateOf(desktopCopy("Busca los equipos Qetara cercanos para elegir un destino.", "Find nearby Qetara devices to choose a recipient.")) }
        val lanDiscovery = remember { DesktopConnectionDiscovery() }
        var isFileDragActive by remember { mutableStateOf(false) }
        var receiverServer by remember { mutableStateOf<PcReceiverServer?>(null) }
        var receiverThread by remember { mutableStateOf<Thread?>(null) }

        val logs = remember { mutableStateListOf<DesktopLogEntry>() }
        val chatMessages = remember { mutableStateListOf<DesktopChatEntry>() }
        val lanPeers = remember { mutableStateListOf<DesktopLanPeer>() }
        val globalLanJoinedFlag = remember { AtomicBoolean(false) }
        val channelReceptionGeneration = remember { AtomicInteger(0) }
        val logListState = rememberLazyListState()
        fun appendLog(message: String, isError: Boolean = false) {
            logs.add(
                DesktopLogEntry(
                    timestamp = LocalTime.now().format(uiLogTimeFormatter),
                    level = if (isError) "ERROR" else "INFO",
                    message = message,
                    isError = isError
                )
            )
            while (logs.size > 500) {
                logs.removeAt(0)
            }
        }

        fun currentConversationKey(): String =
            if (openChatScope == DesktopChatScope.GLOBAL_LAN) desktopConversationKey(DesktopChatScope.GLOBAL_LAN)
            else desktopConversationKey(selectedDirectPeer)

        fun rememberCurrentDraft() {
            conversationDrafts.save(currentConversationKey(), DesktopChatDraft(chatDraftText, chatAttachmentPathText))
        }

        fun markConversationRead(key: String) {
            if (key in unreadConversations) unreadConversations = unreadConversations - key
        }

        fun activateConversation(scope: DesktopChatScope, peer: DesktopLanPeer? = selectedDirectPeer) {
            val currentKey = currentConversationKey()
            val nextKey = if (scope == DesktopChatScope.GLOBAL_LAN) desktopConversationKey(scope)
                else desktopConversationKey(peer)
            if (currentKey != nextKey) {
                val carryUnassignedDraft = (openChatScope == null || openChatScope == DesktopChatScope.DIRECT) &&
                    selectedDirectPeer == null && scope == DesktopChatScope.DIRECT
                rememberCurrentDraft()
                val next = if (carryUnassignedDraft) conversationDrafts.takeUnassigned()
                    else conversationDrafts.restore(nextKey)
                chatDraftText = next.text
                chatAttachmentPathText = next.attachmentPath
            }
            openChatScope = scope
            selectedDirectPeer = peer
            rememberCurrentDraft()
            if (isChatVisible) markConversationRead(nextKey)
            if (messagePhase == DesktopTaskPhase.IDLE || messagePhase == DesktopTaskPhase.ERROR) {
                messagePhase = DesktopTaskPhase.IDLE
                messageStatus = if (scope == DesktopChatScope.GLOBAL_LAN) desktopCopy("Conversación del Canal Wi-Fi.", "Wi-Fi channel conversation.")
                    else desktopCopy("Escribe un mensaje para este equipo.", "Write a message to this device.")
            }
        }

        fun appendChat(entry: DesktopChatEntry) {
            if (entry.direction == DesktopChatDirection.INCOMING) {
                val key = desktopConversationKey(entry.scope, entry.peerAddress, entry.peerId)
                if (!isChatVisible || currentConversationKey() != key) {
                    unreadConversations = unreadConversations + (key to ((unreadConversations[key] ?: 0) + 1))
                    notice = entry.peerLabel + desktopCopy(" te escribió. Abre Mensajes para leerlo.", " sent you a message. Open Messages to read it.")
                }
            }
            chatMessages.add(entry)
            while (chatMessages.size > 200) {
                chatMessages.removeAt(0)
            }
        }

        fun reportChatActivity(originKey: String, status: String) {
            val feedback = desktopChatActivityFeedback(originKey, currentConversationKey(), activeChatCancellation != null, status)
            if (feedback.notice != null) notice = feedback.notice
            else {
                messagePhase = feedback.phase
                messageStatus = feedback.status
            }
        }

        fun upsertLanPeer(peer: DesktopLanPeer) {
            val conversationKey = desktopConversationKey(peer)
            val knownIndex = rememberedChatPeers.indexOfFirst { desktopConversationKey(it) == conversationKey }
            if (knownIndex >= 0) rememberedChatPeers[knownIndex] = peer else rememberedChatPeers.add(peer)
            val sortedPeers = desktopUpsertLanPeer(lanPeers, peer)
            lanPeers.clear()
            lanPeers.addAll(sortedPeers)
            if (selectedDirectPeer == null && chatDraftText.isEmpty() && chatAttachmentPathText.isEmpty()) {
                val firstPeer = lanPeers.firstOrNull { it.sessionActive && desktopConversationPeerId(it) != null }
                if (openChatScope == null || openChatScope == DesktopChatScope.DIRECT) {
                    activateConversation(DesktopChatScope.DIRECT, firstPeer)
                }
            }
        }

        fun mergeLanPeers(peers: List<DesktopLanPeer>) {
            peers.forEach(::upsertLanPeer)
        }

        fun selectSendFiles(files: List<File>, source: String) {
            if (activeSendCancellation != null) return
            if (files.isEmpty()) return
            val readable = files.filter { it.exists() && it.isFile && it.canRead() }
            if (readable.isEmpty()) {
                notice = desktopCopy("Selecciona un archivo. Para enviar una carpeta, comprímela primero.", "Select a file. To send a folder, compress it first.")
                appendLog(notice!!, isError = true)
                return
            }
            selectedSendFiles = mergeDesktopFileSelections(selectedSendFiles, readable)
            sendingPhase = DesktopTaskPhase.IDLE
            sendingProgress = null
            sendingOutcome = null
            val ignored = files.size - readable.size
            sendingStatus = if (selectedSendFiles.size == 1) {
                desktopCopy("Archivo listo: ${selectedSendFiles.first().name}", "${selectedSendFiles.first().name} is ready.")
            } else {
                desktopCopy("${selectedSendFiles.size} archivos listos para enviar.", "${selectedSendFiles.size} files ready to send.")
            }
            appendLog(desktopCopy("$source · Archivos añadidos · ${readable.size}", "$source · Files added · ${readable.size}"))
            if (ignored > 0) notice = desktopCopy("Se omitieron $ignored elementos que no eran archivos legibles.", "Skipped $ignored items that couldn’t be read as files.")
        }

        fun selectSendFile(file: File, source: String) = selectSendFiles(listOf(file), source)

        fun selectChatAttachment(file: File, source: String) {
            if (!file.exists() || !file.isFile || !file.canRead()) {
                if (activeChatCancellation == null) {
                    messagePhase = DesktopTaskPhase.ERROR
                    messageStatus = desktopCopy("Selecciona un archivo que puedas abrir.", "Select a file you can open.")
                } else notice = desktopCopy("No se puede abrir el adjunto elegido. El envío actual continúa.", "Could not open this attachment. Your current transfer continues.")
                appendLog(desktopCopy("Adjunto inválido para chat/canal.", "Invalid chat or channel attachment."), isError = true)
                return
            }
            chatAttachmentPathText = file.absolutePath
            conversationDrafts.save(currentConversationKey(), DesktopChatDraft(chatDraftText, chatAttachmentPathText), attachmentSelected = true)
            if (activeChatCancellation == null) {
                messagePhase = DesktopTaskPhase.IDLE
                messageStatus = desktopCopy("Adjunto listo: ${file.name}", "${file.name} attached.")
            } else {
                notice = desktopCopy("${file.name} preparado para el próximo envío. El envío actual continúa.", "${file.name} is ready for the next message. Your current transfer continues.")
            }
            appendLog(desktopCopy("$source para chat/canal: ${file.name}", "$source for chat or channel · ${file.name}"))
        }

        fun handleDroppedFiles(files: List<File>): Boolean {
            if (showFlash) {
                return flashController.chooseDroppedFiles(files)
            }
            if (isChatVisible) {
                val problem = desktopChatDropIssue(files, chatAttachmentPathText)
                if (problem != null) {
                    notice = problem
                    return false
                }
                selectChatAttachment(files.single(), desktopCopy("Archivo soltado", "File dropped"))
                return true
            }
            if (activeSendCancellation != null) return false
            if (files.none { it.exists() && it.isFile && it.canRead() }) {
                notice = desktopCopy("No se encontró un archivo. Para enviar una carpeta, comprímela primero.", "No file found. To send a folder, compress it first.")
                appendLog(notice!!, isError = true)
                return false
            }
            selectSendFiles(files, desktopCopy("Archivos soltados", "Files dropped"))
            return true
        }

        fun parsePort(): Int? = desktopNumber(portText, 1..65535)
        fun parseRetries(): Int? = desktopNumber(retriesText, 1..10)
        fun parseSessionMinutes(): Long? = desktopNumber(sessionMinutesText, 1..1440)?.toLong()

        val tokenError = when {
            tokenText.isBlank() -> desktopCopy("Crea una sesión o escribe el código del equipo receptor.", "Create a session or enter the receiving device’s code.")
            !desktopValidToken(tokenText) -> desktopCopy("El código debe tener de 4 a 32 letras o números.", "The code must have 4 to 32 letters or digits.")
            else -> null
        }
        val pinError = when {
            pinText.isBlank() -> desktopCopy("Escribe el PIN de 6 dígitos del equipo receptor.", "Enter the receiving device’s 6-digit PIN.")
            !desktopValidPin(pinText) -> desktopCopy("PIN inválido. Usa 6 dígitos.", "Invalid PIN. Enter 6 digits.")
            else -> null
        }
        fun sessionToken() = requireNotNull(tokenText.takeIf(::desktopValidToken)) { tokenError ?: desktopCopy("Código de sesión inválido.", "Invalid session code.") }
        fun sessionPin() = requireNotNull(pinText.takeIf(::desktopValidPin)) { pinError ?: desktopCopy("PIN inválido.", "Invalid PIN.") }
        val portError = if (parsePort() == null) desktopCopy("Puerto inválido. Usa un valor entre 1 y 65535.", "Invalid port. Enter a value from 1 to 65535.") else null
        val retriesError = if (parseRetries() == null) desktopCopy("Usa de 1 a 10 reintentos.", "Use 1 to 10 retries.") else null
        val sessionError = if (parseSessionMinutes() == null) desktopCopy("La sesión debe durar entre 1 y 1440 minutos.", "Choose a session length of 1 to 1440 minutes.") else null
        val outputDirError = run {
            val dir = File(outputDirText.trim())
            when {
                outputDirText.isBlank() -> desktopCopy("Define una carpeta de destino.", "Choose a destination folder.")
                dir.exists() && !dir.isDirectory -> desktopCopy("La ruta de salida no es una carpeta.", "The destination path must be a folder.")
                else -> null
            }
        }
        val hostError = desktopDestinationIssue(hostText, fileRecipient, lanPeers)
        val selectedFilesInspection = rememberDesktopFilesInspection(selectedSendFiles, refreshEnabled = activeSendCancellation == null)
        val fileError = selectedFilesInspection.sendIssue
        val receiverIssues = listOfNotNull(tokenError, pinError, portError, sessionError, outputDirError)
        val sendIssues = listOfNotNull(tokenError, pinError, fileError, hostError, portError, retriesError)
        val sendStepLabel = sendIssues.firstOrNull()?.let { desktopCopy("Siguiente paso: $it", "Next step · $it") } ?: desktopCopy("Estado: listo para enviar", "Ready to send")

        fun savePreferences(showFeedback: Boolean = false) {
            if (portError != null || retriesError != null || sessionError != null || outputDirError != null) {
                if (showFeedback) notice = listOfNotNull(portError, retriesError, sessionError, outputDirError).first()
                return
            }
            runCatching {
                DesktopPreferences(
                    deviceLabel = sanitizePeerLabel(deviceLabelText), outputDirectory = outputDirText,
                    port = parsePort()!!, retries = parseRetries()!!, sessionMinutes = parseSessionMinutes()!!
                ).save(preferencesFile)
            }.onSuccess { if (showFeedback) notice = desktopCopy("Preferencias guardadas en este equipo.", "Preferences saved on this device.") }
                .onFailure { notice = desktopCopy("No se pudieron guardar las preferencias. Puedes seguir usando Qetara.", "Could not save preferences. You can keep using Qetara."); appendLog(it.message ?: desktopCopy("Error al guardar preferencias", "Error saving preferences"), true) }
        }

        fun revokeChannelFileOffers() {
            channelReceptionGeneration.incrementAndGet()
            channelFileOffers.clear()
            channelUploads.cancel()
            channelRequests.revoke(desktopCopy("Solicitud detenida. Vuelve a entrar al canal con Recibir activo y usa Descargar.", "Request stopped. Rejoin the channel with receiving on and choose Download."))
            channelRequestStatuses = channelRequests.snapshot()
            if (activeChatScope == DesktopChatScope.GLOBAL_LAN) {
                messagePhase = DesktopTaskPhase.STOPPING
                messageStatus = desktopCopy("Deteniendo el envío del canal…", "Stopping the channel transfer…")
                chatSends.cancel()
            }
        }

        fun setGlobalLanMembership(joined: Boolean) {
            isGlobalLanJoined = joined
            globalLanJoinedFlag.set(joined)
            if (!joined) revokeChannelFileOffers()
        }

        fun stopDesktopOperationsForExit() {
            lanDiscovery.close()
            flashController.close()
            // Revoke queued EDT callbacks before closing sockets or disposing the window.
            receiverGeneration++
            receiverPhase = DesktopTaskPhase.STOPPING
            receiverExpiresAt = null
            setGlobalLanMembership(false)
            activeSendCancellation?.cancel()
            chatSends.cancel()
            receiverServer?.stop()
        }

        fun channelReceiverActive(): Boolean = DesktopMessageReception(
            receiverGeneration, receiverPhase == DesktopTaskPhase.RUNNING, receiverExpiresAt, isGlobalLanJoined
        ).isActiveFor(receiverGeneration)

        fun startNextChannelFileRequest() {
            if (!isGlobalLanJoined || !channelReceiverActive()) {
                channelRequests.revoke(desktopCopy("Activa Recibir con una sesión vigente y vuelve a solicitar el archivo desde el canal.", "Turn on receiving with an active session and request the file again in the channel."))
                channelRequestStatuses = channelRequests.snapshot()
                return
            }
            val work = channelRequests.next() ?: return
            channelRequestStatuses = channelRequests.snapshot()
            val entry = work.value
            val offer = requireNotNull(decodeDesktopChannelFileOffer(entry.message))
            val request = DesktopChannelFileRequest(
                offerId = offer.id,
                requesterId = localPeerId,
                requesterLabel = sanitizePeerLabel(deviceLabelText),
                requesterIp = null
            )
            val config = runCatching {
                SenderConfig(
                    token = sessionToken(),
                    pin = sessionPin(),
                    targetHost = entry.peerAddress,
                    port = requireNotNull(parsePort()) { desktopCopy("Puerto inválido.", "Invalid port.") },
                    clientId = localPeerId,
                    clientLabel = sanitizePeerLabel(deviceLabelText),
                    retries = requireNotNull(parseRetries()) { desktopCopy("Reintentos inválidos.", "Invalid retry count.") },
                    localNoiseIdentity = noiseIdentity
                )
            }.getOrElse { error ->
                channelRequests.complete(work, actionableDesktopError(error))
                channelRequestStatuses = channelRequests.snapshot()
                startNextChannelFileRequest()
                return
            }
            val requestGeneration = receiverGeneration
            reportChatActivity(desktopConversationKey(DesktopChatScope.GLOBAL_LAN), desktopCopy("Solicitando ${offer.fileName}…", "Requesting ${offer.fileName}…"))
            thread(
                start = true,
                isDaemon = true,
                name = "qetara-channel-file-request"
            ) {
                val result = runCatching {
                    sendMessageToPeer(
                        messageRaw = encodeDesktopChannelFileRequest(request),
                        scope = DesktopChatScope.GLOBAL_LAN,
                        config = config,
                        cancellation = work.cancellation
                    )
                }
                SwingUtilities.invokeLater {
                    if (receiverGeneration != requestGeneration) work.cancellation.cancel()
                    if (!isGlobalLanJoined || !channelReceiverActive()) {
                        channelRequests.revoke(desktopCopy("Activa Recibir con una sesión vigente y vuelve a solicitar el archivo desde el canal.", "Turn on receiving with an active session and request the file again in the channel."))
                    }
                    val error = result.exceptionOrNull()?.let {
                        if (it.message.orEmpty().contains("canal_archivo_ocupado")) desktopCopy("El equipo está enviando otro archivo.", "The other device is sending another file.")
                        else actionableDesktopError(it)
                    }
                    if (channelRequests.complete(work, error)) {
                        val status = if (error == null) {
                            desktopCopy("Solicitud aceptada por ${entry.peerLabel}. La recepción se confirma en Recibir.", "${entry.peerLabel} accepted the request. Check Receive for delivery.")
                        } else {
                            desktopCopy("No se pudo solicitar ${offer.fileName}. Usa Descargar para volver a intentarlo.", "Could not request ${offer.fileName}. Choose Download to try again.")
                        }
                        reportChatActivity(desktopConversationKey(DesktopChatScope.GLOBAL_LAN), status)
                        appendLog(listOfNotNull(status, error).joinToString(" "), isError = error != null)
                    }
                    channelRequestStatuses = channelRequests.snapshot()
                    startNextChannelFileRequest()
                }
            }
        }

        fun sendChannelFileOfferRequest(entry: DesktopChatEntry, automatic: Boolean = false) {
            // The automatic setting never authorizes another mode or rejoining a channel.
            if (entry.scope != DesktopChatScope.GLOBAL_LAN || entry.direction != DesktopChatDirection.INCOMING ||
                (automatic && !autoDownloadChannelFiles)) return
            if (!isGlobalLanJoined || !channelReceiverActive()) {
                notice = desktopCopy("Entra al Canal Wi-Fi y activa Recibir con una sesión vigente antes de descargar.", "Join the Wi-Fi channel and turn on receiving with an active session before downloading.")
                return
            }
            val offer = decodeDesktopChannelFileOffer(entry.message) ?: return
            if (entry.peerAddress.isBlank()) {
                notice = desktopCopy("No encontré la IP del equipo que compartió el archivo.", "Could not find the IP of the device that shared this file.")
                return
            }
            when (channelRequests.enqueue(DesktopChannelOfferKey(entry.peerAddress, offer.id), entry, automatic)) {
                DesktopChannelEnqueueResult.FULL -> notice = desktopCopy("La cola de solicitudes está llena. Usa Descargar en la oferta cuando termine una solicitud.", "The request queue is full. Select Download when another request finishes.")
                DesktopChannelEnqueueResult.DUPLICATE -> if (!automatic) notice = desktopCopy("Este archivo ya tiene una solicitud en curso.", "A request for this file is already in progress.")
                DesktopChannelEnqueueResult.QUEUED -> Unit
            }
            channelRequestStatuses = channelRequests.snapshot()
            startNextChannelFileRequest()
        }

        fun handleChannelFileRequest(entry: DesktopChatEntry): Boolean {
            val request = decodeDesktopChannelFileRequest(entry.message) ?: return false
            check(isGlobalLanJoined && receiverPhase == DesktopTaskPhase.RUNNING) { "canal_no_unido" }
            if (request.requesterId == localPeerId) return true
            val localOffer = channelFileOffers[request.offerId]
                ?: throw IllegalStateException("oferta_archivo_caducada")
            val targetIp = entry.peerAddress
            val token = sessionToken()
            val pin = sessionPin()
            val port = parsePort() ?: throw IllegalStateException("Puerto inválido")
            val retries = parseRetries() ?: throw IllegalStateException("Reintentos inválidos")
            val config = SenderConfig(
                token = token,
                pin = pin,
                targetHost = targetIp,
                port = port,
                clientId = localPeerId,
                clientLabel = sanitizePeerLabel(deviceLabelText),
                retries = retries,
                localNoiseIdentity = noiseIdentity
            )
            val cancellation = channelUploads.tryAcquire()
                ?: throw IllegalStateException("canal_archivo_ocupado: vuelve a solicitarlo cuando termine el envío actual")
            val uploadGeneration = receiverGeneration
            val uploadChannelGeneration = channelReceptionGeneration.get()
            appendLog(desktopCopy("${request.requesterLabel} pidió ${localOffer.offer.fileName}. Enviando...", "${request.requesterLabel} requested ${localOffer.offer.fileName}. Sending…"))
            thread(
                start = true,
                isDaemon = true,
                name = "qetara-channel-file-send"
            ) {
                try {
                    runCatching {
                        cancellation.throwIfCancelled()
                        sendFileToPeer(localOffer.file, config, cancellation)
                    }.onSuccess { result ->
                        SwingUtilities.invokeLater {
                            if (cancellation.isCancelled || !DesktopMessageReception(
                                    receiverGeneration, receiverPhase == DesktopTaskPhase.RUNNING,
                                    receiverExpiresAt, isGlobalLanJoined, channelReceptionGeneration.get()
                                ).isChannelActiveFor(uploadGeneration, uploadChannelGeneration)) return@invokeLater
                            reportChatActivity(desktopConversationKey(DesktopChatScope.GLOBAL_LAN), desktopCopy("Archivo enviado a ${request.requesterLabel}.", "File sent to ${request.requesterLabel}."))
                            appendLog(result)
                        }
                    }.onFailure { error ->
                        SwingUtilities.invokeLater {
                            if (cancellation.isCancelled || !DesktopMessageReception(
                                    receiverGeneration, receiverPhase == DesktopTaskPhase.RUNNING,
                                    receiverExpiresAt, isGlobalLanJoined, channelReceptionGeneration.get()
                                ).isChannelActiveFor(uploadGeneration, uploadChannelGeneration)) return@invokeLater
                            val status = desktopCopy("No se pudo enviar ${localOffer.offer.fileName}.", "Could not send ${localOffer.offer.fileName}.")
                            reportChatActivity(desktopConversationKey(DesktopChatScope.GLOBAL_LAN), status)
                            appendLog("$status ${error.message ?: error::class.java.simpleName}", isError = true)
                        }
                    }
                } finally {
                    channelUploads.release(cancellation)
                }
            }
            return true
        }

        fun refreshLanPeers(manual: Boolean = true) {
            if (lanDiscovery.busy) return
            val port = parsePort() ?: run {
                lanDiscoveryPhase = DesktopTaskPhase.ERROR
                lanDiscoveryStatus = portError ?: desktopCopy("Puerto inválido.", "Invalid port.")
                appendLog(lanDiscoveryStatus, isError = true)
                return
            }
            val request = lanDiscovery.begin(port) ?: return
            val deviceLabel = sanitizePeerLabel(deviceLabelText)

            lanDiscoveryPhase = DesktopTaskPhase.STARTING
            lanDiscoveryStatus = if (manual) desktopCopy("Buscando equipos Qetara en la red...", "Finding Qetara devices on the network…") else desktopCopy("Actualizando equipos de red...", "Refreshing network devices…")
            appendLog(lanDiscoveryStatus)
            thread(
                start = true,
                isDaemon = true,
                name = "wifidrop-desktop-lan-discovery"
            ) {
                val result = runCatching {
                    val endpoints = detectLocalNetworkEndpoints()
                    val scan = if (endpoints.isEmpty()) {
                        DesktopConnectionScanResult(emptyList(), emptySet(), complete = true)
                    } else {
                        discoverDesktopLanPeers(
                            localEndpoints = endpoints,
                            port = request.port,
                            clientId = localPeerId,
                            deviceLabel = deviceLabel
                        )
                    }
                    endpoints to scan
                }
                SwingUtilities.invokeLater {
                    when (lanDiscovery.complete(request, parsePort())) {
                        DesktopConnectionDiscoveryCompletion.IGNORE -> return@invokeLater
                        DesktopConnectionDiscoveryCompletion.STALE -> {
                            lanDiscoveryPhase = DesktopTaskPhase.IDLE
                            lanDiscoveryStatus = desktopCopy("La red o el puerto cambiaron. Vuelve a buscar equipos.", "Network or port changed. Search again.")
                            return@invokeLater
                        }
                        DesktopConnectionDiscoveryCompletion.CURRENT -> Unit
                    }
                    val (endpoints, scan) = result.getOrElse { error ->
                        lanDiscoveryPhase = DesktopTaskPhase.ERROR
                        lanDiscoveryStatus = desktopCopy("No se pudo completar la búsqueda. Vuelve a buscar equipos o escribe su IP.", "Search incomplete. Search again or enter the device’s IP.")
                        appendLog("$lanDiscoveryStatus ${error.message.orEmpty()}", isError = true)
                        return@invokeLater
                    }
                    lanDiscoveryPhase = DesktopTaskPhase.IDLE
                    localNetworkEndpoints = endpoints
                    if (endpoints.isEmpty()) {
                        lanDiscoveryStatus = desktopCopy("No se detectó una IP local para buscar. Puedes conectar escribiendo la IP del receptor.", "No local IP available for discovery. You can enter the receiving device’s IP.")
                        appendLog(lanDiscoveryStatus, isError = manual)
                        return@invokeLater
                    }
                    val reconciled = desktopConnectionReconcilePeers(lanPeers, scan, request.startedAtMs)
                    lanPeers.clear()
                    lanPeers.addAll(reconciled.retained)
                    mergeLanPeers(reconciled.discovered)
                    lanDiscoveryStatus = when {
                        !scan.complete -> desktopCopy("Búsqueda parcial · ${desktopDeviceCount(scan.peers.size)}. Vuelve a buscar para actualizar la lista.", "Partial search · ${desktopDeviceCount(scan.peers.size)}. Search again to refresh.")
                        scan.peers.isEmpty() -> desktopCopy("No hay equipos Qetara visibles en esta búsqueda. Puedes conectar por IP.", "No Qetara devices found. You can connect by IP.")
                        else -> desktopCopy("Equipos detectados: ${scan.peers.size}.", "Devices found · ${scan.peers.size}")
                    }
                    appendLog(lanDiscoveryStatus, isError = false)
                }
            }
            lanDiscoveryPhase = DesktopTaskPhase.RUNNING
        }

        fun startReceiver() {
            if (receiverPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)) return

            val token = runCatching { sessionToken() }
                .getOrElse {
                    receiverPhase = DesktopTaskPhase.ERROR
                    receiverStatus = it.message ?: desktopCopy("Token inválido.", "Invalid session code.")
                    appendLog(receiverStatus, isError = true)
                    return
                }
            val pin = runCatching { sessionPin() }
                .getOrElse {
                    receiverPhase = DesktopTaskPhase.ERROR
                    receiverStatus = it.message ?: desktopCopy("PIN inválido.", "Invalid PIN.")
                    appendLog(receiverStatus, isError = true)
                    return
                }
            val port = parsePort() ?: run {
                receiverPhase = DesktopTaskPhase.ERROR
                receiverStatus = portError ?: desktopCopy("Puerto inválido.", "Invalid port.")
                appendLog(receiverStatus, isError = true)
                return
            }
            val ttlMinutes = parseSessionMinutes() ?: run {
                receiverPhase = DesktopTaskPhase.ERROR
                receiverStatus = sessionError ?: desktopCopy("TTL inválido.", "Invalid session length.")
                appendLog(receiverStatus, isError = true)
                return
            }
            val outDir = File(outputDirText.trim())
            if (outputDirError != null) {
                receiverPhase = DesktopTaskPhase.ERROR
                receiverStatus = outputDirError
                appendLog(receiverStatus, isError = true)
                return
            }
            if (!outDir.exists() && !outDir.mkdirs()) {
                receiverPhase = DesktopTaskPhase.ERROR
                receiverStatus = desktopCopy("No pude crear la carpeta de destino.", "Could not create the destination folder.")
                appendLog(receiverStatus, isError = true)
                return
            }

            val config = ReceiverConfig(
                token = token,
                pin = pin,
                outputDir = outDir,
                port = port,
                deviceLabel = sanitizePeerLabel(deviceLabelText),
                sessionDurationMs = ttlMinutes * 60_000L,
                allowCredentialsShare = allowCredentialsShare,
                localPeerId = localPeerId
            )

            savePreferences()
            val generation = ++receiverGeneration
            val server = PcReceiverServer(
                config = config,
                localNoiseIdentity = noiseIdentity,
                isGlobalLanJoined = { globalLanJoinedFlag.get() },
                onReady = { expiresAt ->
                    SwingUtilities.invokeLater {
                        if (receiverGeneration == generation && receiverPhase == DesktopTaskPhase.STARTING) {
                            receiverPhase = DesktopTaskPhase.RUNNING
                            receiverStatus = desktopCopy("Este equipo ya puede recibir archivos y mensajes.", "This device can now receive files and messages.")
                            receiverExpiresAt = expiresAt
                            appendLog(desktopCopy("Recepción activa en puerto ", "Receiving on port ") + port)
                        }
                    }
                },
                onFileProgress = { name, completed, total, peer ->
                    SwingUtilities.invokeLater {
                        if (receiverGeneration == generation && receiverPhase == DesktopTaskPhase.RUNNING) {
                            receivingProgress = if (total > 0L) (completed.toDouble() / total).toFloat().coerceIn(0f, 1f) else 1f
                            receiverStatus = if (completed == total) desktopCopy("Verificando ", "Verifying ") + name + "…"
                                else desktopCopy("Recibiendo ", "Receiving ") + name + desktopCopy(" de ", " from ") + peer + " · " + (receivingProgress!! * 100).toInt() + "%"
                        }
                    }
                },
                onFileReceived = { file, peer ->
                    SwingUtilities.invokeLater {
                        if (receiverGeneration == generation) {
                            receivingProgress = null
                            receiverStatus = desktopCopy("Recibido: ", "Received · ") + file.name + if (receiverPhase == DesktopTaskPhase.RUNNING) desktopCopy(". Listo para recibir otro archivo.", ". Ready for another file.") else desktopCopy(". Recepción desactivada.", ". Receiving is off.")
                            notice = file.name + desktopCopy(" recibido de ", " received from ") + peer + desktopCopy(". Lo encontrarás en Recibir.", ". Find it in Receive.")
                            addTransfer(DesktopTransferEntry(UUID.randomUUID().toString(), LocalTime.now().format(uiLogTimeFormatter), file.name, file.length(), peer, true, file.absolutePath))
                            appendLog(desktopCopy("Archivo recibido y verificado: ", "File received and verified · ") + file.name)
                        }
                    }
                },
                onTransferError = { error ->
                    SwingUtilities.invokeLater {
                        if (DesktopMessageReception(receiverGeneration, receiverPhase == DesktopTaskPhase.RUNNING,
                                receiverExpiresAt, isGlobalLanJoined).isActiveFor(generation)) {
                            receivingProgress = null
                            receiverStatus = desktopCopy("No se completó el archivo. El receptor sigue disponible.", "File incomplete. The receiver is still available.")
                            notice = actionableDesktopError(error)
                            appendLog(notice!!, true)
                        }
                    }
                },
                onMessageReceived = { entry ->
                    val channelGeneration = channelReceptionGeneration.get()
                    deliverDesktopMessageOnUi {
                        DesktopMessageReception(
                            receiverGeneration, receiverPhase == DesktopTaskPhase.RUNNING,
                            receiverExpiresAt, isGlobalLanJoined, channelReceptionGeneration.get()
                        ).requireDelivery(generation, entry.scope, expectedChannelGeneration = channelGeneration)
                        if (handleChannelFileRequest(entry)) {
                            return@deliverDesktopMessageOnUi
                        }
                        val incomingOffer = decodeDesktopChannelFileOffer(entry.message)
                        appendChat(entry)
                        upsertLanPeer(
                            DesktopLanPeer(
                                id = entry.peerId ?: entry.peerAddress,
                                label = entry.peerLabel,
                                ip = entry.peerAddress,
                                sessionActive = true,
                                trustedByHost = true,
                                globalLanJoined = entry.scope == DesktopChatScope.GLOBAL_LAN,
                                lastSeenAtMs = System.currentTimeMillis()
                            )
                        )
                        val status = if (incomingOffer != null) {
                            desktopCopy("${entry.peerLabel} compartió ${incomingOffer.fileName}.", "${entry.peerLabel} shared ${incomingOffer.fileName}.")
                        } else {
                            desktopCopy("Mensaje recibido de ${entry.peerLabel}.", "Message from ${entry.peerLabel}.")
                        }
                        reportChatActivity(desktopConversationKey(entry.scope, entry.peerAddress, entry.peerId), status)
                        appendLog(desktopCopy("Mensaje recibido de ${entry.peerLabel} @ ${entry.peerAddress}", "Message received from ${entry.peerLabel} @ ${entry.peerAddress}"))
                        if (incomingOffer != null && autoDownloadChannelFiles) {
                            sendChannelFileOfferRequest(entry, automatic = true)
                        }
                    }
                }
            )
            receiverServer = server
            receiverPhase = DesktopTaskPhase.STARTING
            receiverStatus = desktopCopy("Iniciando receptor en puerto $port...", "Starting receiver on port $port…")
            appendLog(desktopCopy("Iniciando receptor en puerto $port. Carpeta: ${outDir.absolutePath}", "Starting receiver on port $port in ${outDir.absolutePath}"))

            val thread = thread(
                start = true,
                isDaemon = true,
                name = "wifidrop-desktop-receiver"
            ) {
                try {
                    server.runBlocking()
                    SwingUtilities.invokeLater {
                        if (receiverGeneration != generation) return@invokeLater
                        val expired = receiverExpiresAt?.let { it <= System.currentTimeMillis() } == true
                        revokeChannelFileOffers()
                        receiverExpiresAt = null
                        receivingProgress = null
                        receiverPhase = DesktopTaskPhase.IDLE
                        receiverStatus = if (expired) desktopCopy("La sesión terminó. Activa Recibir para iniciar otra sesión.", "Session ended. Turn on receiving to start another session.") else desktopCopy("Recepción desactivada.", "Receiving off.")
                        receiverServer = null
                        receiverThread = null
                        appendLog(receiverStatus)
                    }
                } catch (error: Exception) {
                    SwingUtilities.invokeLater {
                        if (receiverGeneration != generation) return@invokeLater
                        revokeChannelFileOffers()
                        receiverExpiresAt = null
                        receivingProgress = null
                        receiverPhase = DesktopTaskPhase.ERROR
                        receiverStatus = actionableDesktopError(error)
                        receiverServer = null
                        receiverThread = null
                        appendLog(receiverStatus, isError = true)
                    }
                }
            }
            receiverThread = thread
        }

        fun stopReceiver() {
            val server = receiverServer
            if (server == null || receiverPhase == DesktopTaskPhase.IDLE || receiverPhase == DesktopTaskPhase.STOPPING) return
            val stoppingThread = receiverThread
            val stopGeneration = ++receiverGeneration
            revokeChannelFileOffers()
            receiverPhase = DesktopTaskPhase.STOPPING
            receiverStatus = desktopCopy("Deteniendo receptor...", "Stopping receiver…")
            appendLog(desktopCopy("Deteniendo receptor...", "Stopping receiver…"))
            thread(
                start = true,
                isDaemon = true,
                name = "wifidrop-desktop-stop"
            ) {
                runCatching { server.stop() }
                awaitDesktopReceiverStop(stoppingThread) {
                    SwingUtilities.invokeLater {
                        if (receiverGeneration == stopGeneration && receiverPhase == DesktopTaskPhase.STOPPING) {
                            receiverStatus = desktopCopy("Cerrando las conexiones y los archivos pendientes…", "Closing connections and pending files…")
                        }
                    }
                }
                SwingUtilities.invokeLater {
                    if (receiverGeneration == stopGeneration && receiverPhase == DesktopTaskPhase.STOPPING) {
                        receiverPhase = DesktopTaskPhase.IDLE
                        receiverStatus = desktopCopy("Recepción desactivada.", "Receiving off.")
                        receiverExpiresAt = null
                        receivingProgress = null
                        receiverServer = null
                        receiverThread = null
                    }
                }
            }
        }

        fun sendFile() {
            if (activeSendCancellation != null) return
            sendingOutcome = null

            val token = runCatching { sessionToken() }
                .getOrElse {
                    sendingPhase = DesktopTaskPhase.ERROR
                    sendingStatus = it.message ?: desktopCopy("Token inválido.", "Invalid session code.")
                    appendLog(sendingStatus, isError = true)
                    return
                }
            val pin = runCatching { sessionPin() }
                .getOrElse {
                    sendingPhase = DesktopTaskPhase.ERROR
                    sendingStatus = it.message ?: desktopCopy("PIN inválido.", "Invalid PIN.")
                    appendLog(sendingStatus, isError = true)
                    return
                }
            val port = parsePort() ?: run {
                sendingPhase = DesktopTaskPhase.ERROR
                sendingStatus = portError ?: desktopCopy("Puerto inválido.", "Invalid port.")
                appendLog(sendingStatus, isError = true)
                return
            }
            val retries = parseRetries() ?: run {
                sendingPhase = DesktopTaskPhase.ERROR
                sendingStatus = retriesError ?: desktopCopy("Reintentos inválidos.", "Invalid retry count.")
                appendLog(sendingStatus, isError = true)
                return
            }
            val host = hostText.trim()
            if (hostError != null) {
                sendingPhase = DesktopTaskPhase.ERROR
                sendingStatus = hostError
                appendLog(sendingStatus, isError = true)
                return
            }
            val files = selectedSendFiles.toList()
            if (fileError != null) {
                sendingPhase = DesktopTaskPhase.ERROR
                sendingStatus = fileError
                appendLog(sendingStatus, isError = true)
                return
            }

            val senderConfig = SenderConfig(
                token = token,
                pin = pin,
                targetHost = host,
                port = port,
                clientId = localPeerId,
                clientLabel = sanitizePeerLabel(deviceLabelText),
                retries = retries,
                localNoiseIdentity = noiseIdentity
            )

            val cancellation = DesktopTransferCancellation()
            val destination = desktopTransferDestination(lanPeers.toList(), host)
            activeSendCancellation = cancellation
            sendingProgress = null
            sendingPhase = DesktopTaskPhase.STARTING
            sendingStatus = if (files.size == 1) {
                desktopFilePreparationStatus(files.first(), 0, files.size, destination)
            } else {
                desktopCopy("Preparando ${files.size} archivos para $destination…", "Preparing ${files.size} files for $destination…")
            }
            appendLog(sendingStatus)
            thread(
                start = true,
                isDaemon = true,
                name = "wifidrop-desktop-send"
            ) {
                var completedCount = 0
                try {
                    files.forEachIndexed { index, file ->
                        cancellation.throwIfCancelled()
                        SwingUtilities.invokeLater {
                            if (activeSendCancellation === cancellation && !cancellation.isCancelled) {
                                sendingPhase = DesktopTaskPhase.STARTING
                                sendingProgress = null
                                sendingStatus = desktopFilePreparationStatus(file, index, files.size, destination)
                            }
                        }
                        val result = sendFileToPeer(file, senderConfig, cancellation) { sent, total ->
                            SwingUtilities.invokeLater {
                                if (activeSendCancellation === cancellation && !cancellation.isCancelled) {
                                    sendingPhase = DesktopTaskPhase.RUNNING
                                    val fileProgress = if (total > 0L) (sent.toDouble() / total).coerceIn(0.0, 1.0) else 1.0
                                    sendingProgress = ((index + fileProgress) / files.size).toFloat().coerceIn(0f, 1f)
                                    val prefix = if (files.size > 1) desktopCopy("Archivo ${index + 1} de ${files.size} · ", "File ${index + 1} of ${files.size} · ") else ""
                                    sendingStatus = if (sent == total) desktopCopy("$prefix Verificando ${file.name}…", "$prefix Verifying ${file.name}…")
                                        else desktopCopy("$prefix Enviando ${file.name} · ${(fileProgress * 100).toInt()}% · ${formatBytes(sent)} de ${formatBytes(total)}", "$prefix Sending ${file.name} · ${(fileProgress * 100).toInt()}% · ${formatBytes(sent)} of ${formatBytes(total)}")
                                }
                            }
                        }
                        completedCount = index + 1
                        val completedForFile = completedCount
                        SwingUtilities.invokeLater {
                            if (activeSendCancellation !== cancellation) return@invokeLater
                            selectedSendFiles = removeDesktopSelectedFile(selectedSendFiles, file)
                            addTransfer(DesktopTransferEntry(UUID.randomUUID().toString(), LocalTime.now().format(uiLogTimeFormatter), file.name, file.length(), destination, false))
                            if (!cancellation.isCancelled) {
                                sendingProgress = completedForFile.toFloat() / files.size
                                sendingStatus = if (files.size == 1) result else desktopCopy("$completedForFile de ${files.size} archivos enviados y verificados.", "$completedForFile of ${files.size} files sent and verified.")
                            }
                            appendLog(result)
                        }
                    }
                    SwingUtilities.invokeLater {
                        if (activeSendCancellation !== cancellation) return@invokeLater
                        activeSendCancellation = null
                        sendingProgress = 1f
                        notice = if (files.size == 1) {
                            desktopCopy("${files.first().name} enviado y verificado por el equipo receptor.", "${files.first().name} sent and verified by the receiving device.")
                        } else {
                            desktopCopy("${files.size} archivos enviados y verificados por el equipo receptor.", "${files.size} files sent and verified by the receiving device.")
                        }
                        sendingPhase = DesktopTaskPhase.IDLE
                        sendingOutcome = DesktopSendOutcome.COMPLETED
                        sendingStatus = if (files.size == 1) desktopCopy("Transferencia completada y verificada.", "Transfer complete and verified.")
                            else desktopCopy("Lote completado: ${files.size} archivos verificados.", "Batch complete. ${files.size} files verified.")
                        upsertLanPeer(desktopPeerAfterFileSent(lanPeers.toList(), host, System.currentTimeMillis()))
                        appendLog(sendingStatus)
                    }
                } catch (error: Exception) {
                    SwingUtilities.invokeLater {
                        if (activeSendCancellation !== cancellation) return@invokeLater
                        sendingPhase = DesktopTaskPhase.ERROR
                        activeSendCancellation = null
                        sendingProgress = null
                        if (cancellation.isCancelled) {
                            sendingPhase = DesktopTaskPhase.IDLE
                            sendingOutcome = DesktopSendOutcome.CANCELLED
                            sendingStatus = if (files.size == 1) {
                                desktopCopy("Envío cancelado. Puedes volver a enviarlo para reanudarlo.", "Transfer canceled. Send again to resume.")
                            } else {
                                desktopCopy("Lote cancelado después de $completedCount de ${files.size} archivos. Los pendientes siguen seleccionados.", "Batch canceled after $completedCount of ${files.size} files. Pending files are still selected.")
                            }
                            appendLog(sendingStatus)
                        } else {
                            val detail = actionableDesktopSendError(error)
                            sendingStatus = if (files.size == 1) detail
                                else desktopCopy("El lote se detuvo después de $completedCount de ${files.size} archivos. $detail", "The batch stopped after $completedCount of ${files.size} files. $detail")
                            appendLog(sendingStatus, isError = true)
                        }
                    }
                }
            }
        }

        fun sendChatMessage(scope: DesktopChatScope) {
            if (activeChatCancellation != null) return

            val token = runCatching { sessionToken() }
                .getOrElse {
                    messagePhase = DesktopTaskPhase.ERROR
                    messageStatus = it.message ?: desktopCopy("Token inválido.", "Invalid session code.")
                    appendLog(messageStatus, isError = true)
                    return
                }
            val pin = runCatching { sessionPin() }
                .getOrElse {
                    messagePhase = DesktopTaskPhase.ERROR
                    messageStatus = it.message ?: desktopCopy("PIN inválido.", "Invalid PIN.")
                    appendLog(messageStatus, isError = true)
                    return
                }
            val port = parsePort() ?: run {
                messagePhase = DesktopTaskPhase.ERROR
                messageStatus = portError ?: desktopCopy("Puerto inválido.", "Invalid port.")
                appendLog(messageStatus, isError = true)
                return
            }
            val retries = parseRetries() ?: run {
                messagePhase = DesktopTaskPhase.ERROR
                messageStatus = retriesError ?: desktopCopy("Reintentos inválidos.", "Invalid retry count.")
                appendLog(messageStatus, isError = true)
                return
            }
            val message = chatDraftText.trim().takeIf { it.isNotBlank() }?.let { rawMessage ->
                runCatching { requireValidMessage(rawMessage) }.getOrElse {
                    messagePhase = DesktopTaskPhase.ERROR
                    messageStatus = desktopMessageIssue(rawMessage) ?: desktopCopy("Escribe un mensaje.", "Write a message.")
                    appendLog(it.message ?: messageStatus, isError = true)
                    return
                }
            }
            val attachment = chatAttachmentPathText.trim().takeIf { it.isNotBlank() }?.let(::File)
            if (message == null && attachment == null) {
                messagePhase = DesktopTaskPhase.ERROR
                messageStatus = desktopCopy("Escribe un mensaje o adjunta un archivo.", "Write a message or attach a file.")
                appendLog(messageStatus, isError = true)
                return
            }
            if (attachment != null && (!attachment.exists() || !attachment.isFile || !attachment.canRead())) {
                messagePhase = DesktopTaskPhase.ERROR
                messageStatus = desktopCopy("No se puede abrir el archivo adjunto. Elige otro o quítalo para enviar sólo el texto.", "Cannot open this attachment. Choose another file or remove it to send only the text.")
                appendLog(messageStatus, isError = true)
                return
            }
            desktopChannelPublicationIssue(scope, attachment != null, channelReceiverActive())?.let { issue ->
                messageStatus = issue
                notice = issue
                appendLog(issue)
                return
            }
            if (scope == DesktopChatScope.GLOBAL_LAN && !isGlobalLanJoined) {
                messageStatus = desktopCopy("Únete al canal para publicar.", "Join the channel to post.")
                return
            }
            val activeLanPeers = lanPeers
                .filter { it.sessionActive && it.ip.isNotBlank() }
                .distinctBy { it.ip }
            val targets = when (scope) {
                DesktopChatScope.DIRECT -> {
                    listOfNotNull(desktopDirectConversationTarget(activeLanPeers, selectedDirectPeer))
                }
                DesktopChatScope.GLOBAL_LAN -> activeLanPeers.filter { it.globalLanJoined }
            }
            if (targets.isEmpty()) {
                messagePhase = DesktopTaskPhase.ERROR
                messageStatus = when (scope) {
                    DesktopChatScope.DIRECT -> desktopCopy("No hay un equipo de red seleccionado para chat.", "Choose a device to chat with.")
                    DesktopChatScope.GLOBAL_LAN -> desktopCopy("No hay equipos Qetara visibles en Canal Wi-Fi.", "No Qetara devices visible in the Wi-Fi channel.")
                }
                appendLog(messageStatus, isError = true)
                refreshLanPeers(manual = false)
                return
            }

            val cancellation = chatSends.tryAcquire() ?: return
            activeChatCancellation = cancellation
            activeChatScope = scope
            rememberCurrentDraft()
            val sendingConversationKey = if (scope == DesktopChatScope.GLOBAL_LAN) desktopConversationKey(scope)
                else desktopConversationKey(targets.first())
            val sentDraft = conversationDrafts.snapshot(sendingConversationKey)
            val targetLabel = if (scope == DesktopChatScope.GLOBAL_LAN) {
                desktopCopy("Canal Wi-Fi", "Wi-Fi channel")
            } else {
                targets.first().label.ifBlank { targets.first().ip }
            }
            val baseConfig = SenderConfig(
                token = token,
                pin = pin,
                targetHost = targets.first().ip,
                port = port,
                clientId = localPeerId,
                clientLabel = sanitizePeerLabel(deviceLabelText),
                retries = retries,
                localNoiseIdentity = noiseIdentity
            )
            val channelFileOffer = if (scope == DesktopChatScope.GLOBAL_LAN && attachment != null) {
                DesktopChannelFileOffer(
                    id = UUID.randomUUID().toString(),
                    fileName = sanitizeFileName(attachment.name),
                    fileSizeBytes = attachment.length(),
                    senderId = localPeerId,
                    senderLabel = sanitizePeerLabel(deviceLabelText),
                    senderIp = null,
                    createdAtMs = System.currentTimeMillis()
                )
            } else {
                null
            }
            val channelFileOfferPayload = channelFileOffer?.let { offer ->
                channelFileOffers[offer.id] = DesktopLocalChannelFileOffer(
                    offer = offer,
                    file = attachment!!
                )
                encodeDesktopChannelFileOffer(offer)
            }
            val channelOfferExpiresAt = receiverExpiresAt

            messagePhase = DesktopTaskPhase.STARTING
            val payloadLabel = when {
                message != null && attachment != null -> desktopCopy("mensaje y archivo", "message and file")
                attachment != null -> desktopCopy("archivo", "file")
                else -> desktopCopy("mensaje", "message")
            }
            val recipients = if (targets.size == 1) targetLabel else desktopCopy("${targets.size} equipos", "${targets.size} devices")
            messageStatus = desktopCopy("Enviando $payloadLabel a $recipients…", "Sending $payloadLabel to $recipients…")
            appendLog(messageStatus)
            thread(
                start = true,
                isDaemon = true,
                name = "wifidrop-desktop-message"
            ) {
                val failures = mutableListOf<DesktopDeliveryFailure>()
                val messageTargets = mutableListOf<DesktopLanPeer>()
                val fileTargets = mutableListOf<DesktopLanPeer>()
                val offerTargets = mutableListOf<DesktopLanPeer>()
                targets.forEach { peer ->
                    if (cancellation.isCancelled) return@forEach
                    val peerConfig = baseConfig.copy(targetHost = peer.ip)
                    if (message != null) {
                        runCatching {
                            sendMessageToPeer(
                                messageRaw = message,
                                scope = scope,
                                config = peerConfig,
                                cancellation = cancellation
                            )
                        }.onSuccess {
                            messageTargets.add(peer)
                        }.onFailure { error ->
                            if (!cancellation.isCancelled) failures.add(DesktopDeliveryFailure(peer.ip,
                                desktopCopy("mensaje", "message"), actionableDesktopError(error)))
                        }
                    }
                    if (cancellation.isCancelled) return@forEach
                    if (channelFileOfferPayload != null) {
                        runCatching {
                            check(channelOfferExpiresAt != null && System.currentTimeMillis() < channelOfferExpiresAt &&
                                channelFileOffers.containsKey(requireNotNull(channelFileOffer).id)) { "sesion_expirada_o_detenida" }
                            sendMessageToPeer(
                                messageRaw = channelFileOfferPayload,
                                scope = DesktopChatScope.GLOBAL_LAN,
                                config = peerConfig,
                                cancellation = cancellation
                            )
                        }.onSuccess {
                            offerTargets.add(peer)
                        }.onFailure { error ->
                            if (!cancellation.isCancelled) failures.add(DesktopDeliveryFailure(peer.ip,
                                desktopCopy("archivo", "file"), actionableDesktopSendError(error)))
                        }
                    } else if (attachment != null) {
                        runCatching {
                            sendFileToPeer(attachment, peerConfig, cancellation)
                        }.onSuccess {
                            fileTargets.add(peer)
                        }.onFailure { error ->
                            if (!cancellation.isCancelled) failures.add(DesktopDeliveryFailure(peer.ip,
                                desktopCopy("archivo", "file"), actionableDesktopSendError(error)))
                        }
                    }
                }
                SwingUtilities.invokeLater {
                    if (activeChatCancellation !== cancellation || !chatSends.isCurrent(cancellation)) return@invokeLater
                    chatSends.release(cancellation)
                    activeChatCancellation = null
                    activeChatScope = null
                    if (channelFileOffer != null && offerTargets.isEmpty()) channelFileOffers.remove(channelFileOffer.id)
                    if (message != null && messageTargets.isNotEmpty()) {
                        appendChat(
                            DesktopChatEntry(
                                timestamp = LocalTime.now().format(uiLogTimeFormatter),
                                scope = scope,
                                direction = DesktopChatDirection.OUTGOING,
                                peerLabel = targetLabel,
                                peerAddress = messageTargets.joinToString(", ") { it.ip },
                                message = message,
                                peerId = if (scope == DesktopChatScope.DIRECT) desktopConversationPeerId(targets.first()) else null
                            )
                        )
                    }
                    if (attachment != null && (fileTargets.isNotEmpty() || offerTargets.isNotEmpty())) {
                        appendChat(
                            DesktopChatEntry(
                                timestamp = LocalTime.now().format(uiLogTimeFormatter),
                                scope = scope,
                                direction = DesktopChatDirection.OUTGOING,
                                peerLabel = targetLabel,
                                peerAddress = (fileTargets + offerTargets).joinToString(", ") { it.ip },
                                message = channelFileOfferPayload ?: desktopCopy("Archivo enviado: ${attachment.name}", "File sent · ${attachment.name}"),
                                peerId = if (scope == DesktopChatScope.DIRECT) desktopConversationPeerId(targets.first()) else null
                            )
                        )
                    }
                    rememberCurrentDraft()
                    conversationDrafts.acknowledgeDelivery(
                        sendingConversationKey,
                        expectedRecipients = targets.map { it.ip }.toSet(),
                        textRecipients = messageTargets.map { it.ip }.toSet(),
                        attachmentRecipients = (fileTargets + offerTargets).map { it.ip }.toSet(),
                        sentText = message,
                        sentAttachmentPath = attachment?.absolutePath,
                        sentDraft = sentDraft
                    )
                    if (currentConversationKey() == sendingConversationKey) {
                        val remainingDraft = conversationDrafts.restore(sendingConversationKey)
                        chatDraftText = remainingDraft.text
                        chatAttachmentPathText = remainingDraft.attachmentPath
                    }
                    if (cancellation.isCancelled) {
                        messagePhase = DesktopTaskPhase.IDLE
                        messageStatus = desktopCopy("Envío detenido. Conservamos el contenido que no tiene confirmación. Comprueba el otro equipo antes de repetirlo.", "Sending stopped. We kept the unconfirmed content. Check the other device before sending again.")
                        appendLog(messageStatus)
                    } else if (failures.isEmpty()) {
                        messagePhase = DesktopTaskPhase.IDLE
                        messageStatus = when {
                            message != null && attachment != null && scope == DesktopChatScope.GLOBAL_LAN ->
                                desktopCopy("Mensaje y archivo publicados en Canal Wi-Fi (${desktopDeviceCount(targets.size)}).", "Message and file posted in the Wi-Fi channel (${desktopDeviceCount(targets.size)}).")
                            message != null && attachment != null ->
                                desktopCopy("Mensaje y archivo enviados a ${targets.first().label.ifBlank { targets.first().ip }}.", "Message and file sent to ${targets.first().label.ifBlank { targets.first().ip }}.")
                            attachment != null && scope == DesktopChatScope.GLOBAL_LAN ->
                                desktopCopy("Archivo publicado en Canal Wi-Fi (${desktopDeviceCount(targets.size)}).", "File posted in the Wi-Fi channel (${desktopDeviceCount(targets.size)}).")
                            attachment != null ->
                                desktopCopy("Archivo enviado a ${targets.first().label.ifBlank { targets.first().ip }}.", "File sent to ${targets.first().label.ifBlank { targets.first().ip }}.")
                            scope == DesktopChatScope.GLOBAL_LAN ->
                                desktopCopy("Mensaje publicado en Canal Wi-Fi (${desktopDeviceCount(targets.size)}).", "Message posted in the Wi-Fi channel (${desktopDeviceCount(targets.size)}).")
                            else ->
                                desktopCopy("Mensaje enviado a ${targets.first().label.ifBlank { targets.first().ip }}.", "Message sent to ${targets.first().label.ifBlank { targets.first().ip }}.")
                        }
                        appendLog(messageStatus)
                    } else {
                        messagePhase = DesktopTaskPhase.ERROR
                        val sentCount = messageTargets.size + fileTargets.size + offerTargets.size
                        messageStatus = if (sentCount > 0) {
                            val deliveredParts = buildList {
                                if (message != null) add(desktopCopy("mensaje ${messageTargets.size}/${targets.size}", "message ${messageTargets.size}/${targets.size}"))
                                if (attachment != null) add(desktopCopy("archivo ${fileTargets.size + offerTargets.size}/${targets.size}", "file ${fileTargets.size + offerTargets.size}/${targets.size}"))
                            }.joinToString(", ")
                            desktopCopy("Envío parcial · $deliveredParts. Conservamos lo pendiente en el borrador.", "Partially sent · $deliveredParts. Pending content is still in the draft.") +
                                if (scope == DesktopChatScope.GLOBAL_LAN) desktopCopy(" Repetir lo enviará otra vez a todos los equipos del canal.", " Sending again will send it to all devices in the channel.") else ""
                        } else {
                            failures.firstOrNull()?.reason ?: desktopCopy("No se pudo enviar.", "Could not send.")
                        }
                        failures.forEach { appendLog(it.logLine(), isError = true) }
                    }
                    val completion = desktopChatCompletionFeedback(
                        sendingConversationKey, currentConversationKey(), targetLabel, messagePhase, messageStatus
                    )
                    messagePhase = completion.phase
                    messageStatus = completion.status
                    completion.notice?.let { notice = it }
                }
            }
            messagePhase = DesktopTaskPhase.RUNNING
        }

        LaunchedEffect(Unit) { refreshLanPeers(manual = false) }
        // Refresh addresses from the OS without initiating discovery or sending traffic.
        LaunchedEffect(showFlash, receiverPhase) {
            while (true) {
                val observed = localNetworkEndpoints
                val latest = withContext(Dispatchers.IO) { detectLocalNetworkEndpoints() }
                if (localNetworkEndpoints == observed && observed != latest) {
                    localNetworkEndpoints = latest
                    if (desktopLocalNetworkChanged(observed, latest)) {
                        lanDiscovery.invalidate()
                        for (i in lanPeers.indices) lanPeers[i] = lanPeers[i].copy(sessionActive = false, globalLanJoined = false)
                        lanDiscoveryStatus = desktopCopy("Cambió la red local. Vuelve a buscar equipos.", "Your network changed. Find devices again.")
                    }
                }
                delay(if (showFlash || receiverPhase == DesktopTaskPhase.RUNNING) 5_000L else 15_000L)
            }
        }
        LaunchedEffect(notice) {
            if (notice != null) { delay(12_000); notice = null }
        }
        LaunchedEffect(receiverExpiresAt) {
            while (receiverExpiresAt != null) {
                val remainingMs = (receiverExpiresAt!! - System.currentTimeMillis()).coerceAtLeast(0)
                val remaining = (remainingMs + 59_999L) / 60_000L
                sessionRemaining = if (remainingMs >= 60_000L) remaining.toString() + desktopCopy(" min restantes", " min left") else desktopCopy("menos de 1 min", "under 1 min")
                delay(1_000)
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                stopDesktopOperationsForExit()
            }
        }
        val windowIcon = remember { QetaraWindowIconPainter() }
        val availableWindowBounds = remember { java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }
        val primaryLocalEndpoint = desktopConnectionPrimaryEndpoint(localNetworkEndpoints)

        fun hasWorkInProgress() = desktopExitNeedsConfirmation(
            otherOperationActive = activeSendCancellation != null || receivingProgress != null ||
                activeChatCancellation != null || flashController.state.busy || flashController.state.session.approvals.isNotEmpty(),
            channelUploads = channelUploads,
            channelRequests = channelRequests
        )
        fun hasUnsentText() = chatDraftText.isNotBlank() || conversationDrafts.hasUnsentText || flashController.state.textDraft.isNotBlank()

        Window(
            onCloseRequest = {
                if (hasWorkInProgress() || hasUnsentText()) {
                    showCloseDialog = true
                } else {
                    stopDesktopOperationsForExit()
                    savePreferences()
                    exitApplication()
                }
            },
            title = "Qetara PC",
            state = rememberWindowState(
                width = minOf(1160, (availableWindowBounds.width - 32).coerceAtLeast(640)).dp,
                height = minOf(860, (availableWindowBounds.height - 32).coerceAtLeast(480)).dp,
                position = WindowPosition(Alignment.Center)
            ),
            icon = windowIcon
        ) {
            DisposableEffect(window) {
                window.minimumSize = java.awt.Dimension(
                    minOf(800, (availableWindowBounds.width - 32).coerceAtLeast(640)),
                    minOf(620, (availableWindowBounds.height - 32).coerceAtLeast(480))
                )
                onDispose { isFileDragActive = false }
            }
            MaterialTheme(colors = qetaraDesktopColors, typography = qetaraTypography, shapes = qetaraShapes) {
                val actions = DesktopWorkspaceActions(
                    onLeaveFlash = { showFlash = false },
                    onOpenFlash = {
                        if (!showFlash) {
                            isChatVisible = false
                            showFlash = true
                        }
                    },
                    onTokenChange = { revokeChannelFileOffers(); tokenText = desktopTokenInput(it) },
                    onPinChange = { revokeChannelFileOffers(); pinText = it.trim() },
                    onDeviceNameChange = { deviceLabelText = it.take(64) },
                    onOutputDirectoryChange = { outputDirText = it },
                    onHostChange = {
                        if (it.trim() != hostText) {
                            fileRecipient = null
                            hostText = it.trim()
                        }
                    },
                    onPortChange = {
                        val nextPort = it.trim()
                        if (nextPort != portText) {
                            portText = nextPort
                            lanDiscovery.invalidate()
                            lanPeers.clear()
                            if (!lanDiscovery.busy) lanDiscoveryPhase = DesktopTaskPhase.IDLE
                            lanDiscoveryStatus = desktopCopy("El puerto cambió. Busca equipos con el nuevo puerto.", "The port changed. Find devices on the new port.")
                        }
                    },
                    onRetriesChange = { retriesText = it.trim() },
                    onSessionMinutesChange = { sessionMinutesText = it.trim() },
                    onCreateSession = {
                        revokeChannelFileOffers()
                        tokenText = randomToken()
                        pinText = randomPin()
                        notice = desktopCopy("Sesión creada. Activa Recibir aquí y escribe este código y PIN en el otro equipo.", "Session created. Start receiving here and enter this code and PIN on the other device.")
                    },
                    onCopySession = {
                        runCatching {
                            copyToClipboard(desktopConnectionSessionDetails(primaryLocalEndpoint?.address, portText, tokenText, pinText))
                        }.onSuccess {
                            notice = if (primaryLocalEndpoint == null) {
                                desktopCopy("Sesión copiada sin IP automática. Elige la dirección del receptor en Ajustes → Red local.", "Session copied without an IP. Find the receiving address in Settings → Local network.")
                            } else desktopCopy("Datos de conexión copiados. Compártelos con la persona que conectará el otro equipo.", "Connection details copied. Share them with the person connecting the other device.")
                        }
                            .onFailure { notice = desktopCopy("No se pudo copiar. Puedes seleccionar los datos manualmente.", "Could not copy. You can select the details manually.") }
                    },
                    onChooseFile = {
                        val current = selectedSendFiles.firstOrNull()?.absolutePath.orEmpty()
                        selectSendFiles(chooseFilePaths(current, window).map(::File), desktopCopy("Selector", "File picker"))
                    },
                    onClearFiles = {
                        if (activeSendCancellation == null) {
                            selectedSendFiles = emptyList()
                            sendingProgress = null
                            sendingOutcome = null
                            sendingStatus = desktopCopy("Elige uno o varios archivos para compartir.", "Select one or more files to share.")
                            sendingPhase = DesktopTaskPhase.IDLE
                        }
                    },
                    onRemoveFile = { file ->
                        if (activeSendCancellation == null) {
                            selectedSendFiles = removeDesktopSelectedFile(selectedSendFiles, file)
                            sendingProgress = null
                            sendingOutcome = null
                            sendingPhase = DesktopTaskPhase.IDLE
                            sendingStatus = when (selectedSendFiles.size) {
                                0 -> desktopCopy("Elige uno o varios archivos para compartir.", "Select one or more files to share.")
                                1 -> desktopCopy("Archivo listo: ${selectedSendFiles.first().name}", "${selectedSendFiles.first().name} is ready.")
                                else -> desktopCopy("${selectedSendFiles.size} archivos listos para enviar.", "${selectedSendFiles.size} files ready to send.")
                            }
                        }
                    },
                    onChooseDirectory = { chooseDirectoryPath(outputDirText, window)?.let { outputDirText = it; savePreferences() } },
                    onOpenDirectory = {
                        runCatching {
                            val directory = File(outputDirText)
                            require(directory.isDirectory || directory.mkdirs()) { desktopCopy("No se pudo crear la carpeta.", "Could not create the folder.") }
                            Desktop.getDesktop().open(directory)
                        }.onFailure { notice = desktopCopy("No se pudo abrir la carpeta. Revisa la ruta en Recibir.", "Could not open the folder. Check the path in Receive.") }
                    },
                    onOpenReceivedFile = { file ->
                        runCatching { Desktop.getDesktop().open(File(file).parentFile) }
                            .onFailure { notice = desktopCopy("No se pudo abrir la carpeta de este archivo.", "Could not open the folder containing this file.") }
                    },
                    onRefreshPeers = { refreshLanPeers() },
                    onSelectPeer = { peer ->
                        if (activeSendCancellation == null) {
                            hostText = peer.ip
                            fileRecipient = peer
                            if (selectedDirectPeer == null && chatDraftText.isEmpty() && chatAttachmentPathText.isEmpty() &&
                                (openChatScope == null || openChatScope == DesktopChatScope.DIRECT)) {
                                activateConversation(DesktopChatScope.DIRECT, peer)
                            }
                            notice = desktopCopy("Destino: ${peer.label}. Usa su mismo código y PIN.", "Sending to ${peer.label}. Use the same code and PIN.")
                        }
                    },
                    onStartReceiver = { startReceiver() },
                    onStopReceiver = { stopReceiver() },
                    onSend = { sendFile() },
                    onCancelSend = {
                        sendingPhase = DesktopTaskPhase.STOPPING
                        sendingStatus = desktopCopy("Cancelando envío…", "Canceling transfer…")
                        activeSendCancellation?.cancel()
                    },
                    onDismissNotice = { notice = null },
                    onChatVisibilityChange = { visible ->
                        isChatVisible = visible
                        rememberCurrentDraft()
                        if (visible) {
                            if (chatDraftText.isEmpty() && chatAttachmentPathText.isEmpty() &&
                                currentConversationKey() !in unreadConversations && unreadConversations.isNotEmpty()) {
                                val nextKey = unreadConversations.keys.first()
                                if (nextKey.startsWith(DesktopChatScope.GLOBAL_LAN.name + ":")) {
                                    activateConversation(DesktopChatScope.GLOBAL_LAN)
                                } else {
                                    desktopConversationPeers(lanPeers, chatMessages, rememberedChatPeers)
                                        .firstOrNull { desktopConversationKey(it) == nextKey }
                                        ?.let { activateConversation(DesktopChatScope.DIRECT, it) }
                                }
                            }
                            markConversationRead(currentConversationKey())
                        }
                    },
                    onSaveSettings = { savePreferences(showFeedback = true) },
                    onCopyFingerprint = {
                        runCatching { copyToClipboard(desktopIdentityFingerprint(noiseIdentity.publicKey)) }
                            .onSuccess { notice = desktopCopy("Huella de este equipo copiada.", "This device’s fingerprint was copied.") }
                            .onFailure { notice = desktopCopy("No se pudo copiar. Puedes seleccionar la huella manualmente.", "Could not copy. You can select the fingerprint manually.") }
                    },
                    onOpenSource = { runCatching { openDeveloperGithub() }.onFailure { notice = desktopCopy("No se pudo abrir GitHub en el navegador.", "Could not open GitHub in the browser.") } }
                )
                DesktopWorkspace(
                    modifier = Modifier.desktopFileDropTarget(
                        enabled = if (showFlash) flashController.state.canAttachFiles else isChatVisible || activeSendCancellation == null,
                        onDragActiveChange = { isFileDragActive = it },
                        onFilesDropped = ::handleDroppedFiles,
                        onFailure = { error ->
                            if (showFlash) flashController.fileDropFailed()
                            else notice = desktopCopy("No se pudieron leer los archivos soltados. Vuelve a arrastrarlos o usa Elegir archivo.", "Could not read the dropped files. Drop them again or choose files.")
                            appendLog(desktopCopy("No se pudieron leer los archivos soltados: ${error.message ?: error::class.java.simpleName}", "Could not read the dropped files · ${error.message ?: error::class.java.simpleName}"), isError = true)
                        }
                    ),
                    state = DesktopWorkspaceState(
                        token = tokenText, pin = pinText, deviceName = deviceLabelText,
                        outputDirectory = outputDirText, host = hostText, fileRecipient = fileRecipient,
                        filePaths = selectedSendFiles.map { it.absolutePath }, selectedFilesInspection = selectedFilesInspection,
                        port = portText, retries = retriesText, sessionMinutes = sessionMinutesText,
                        localEndpoints = localNetworkEndpoints, peers = lanPeers.toList(),
                        discoveryPhase = lanDiscoveryPhase, discoveryStatus = lanDiscoveryStatus,
                        receiverPhase = receiverPhase, receiverStatus = receiverStatus,
                        sendingPhase = sendingPhase, sendingStatus = sendingStatus, sendingOutcome = sendingOutcome,
                        sendingProgress = sendingProgress, receivingProgress = receivingProgress,
                        receiverIssues = receiverIssues, sendIssues = sendIssues,
                        credentialsReady = tokenError == null && pinError == null,
                        isFileDragActive = isFileDragActive,
                        transfers = transfers.toList(), notice = notice, sessionRemaining = sessionRemaining,
                        unreadMessages = unreadConversations.values.sum(),
                        messageSending = activeChatCancellation != null,
                        identityFingerprint = desktopIdentityFingerprint(noiseIdentity.publicKey),
                        flashActive = flashController.state.session.active,
                        flashApprovals = flashController.state.session.approvals.size
                    ),
                    actions = actions,
                    chatContent = { onOpenReceive ->
                        val scope = openChatScope ?: DesktopChatScope.DIRECT
                        DesktopChatTabs(scope, unreadConversations, isGlobalLanJoined,
                            onDirect = { activateConversation(DesktopChatScope.DIRECT) },
                            onChannel = {
                                if (!isGlobalLanJoined) setGlobalLanMembership(true)
                                activateConversation(DesktopChatScope.GLOBAL_LAN)
                                refreshLanPeers(false)
                            },
                            onLeave = { setGlobalLanMembership(false); activateConversation(DesktopChatScope.DIRECT) }
                        )
                        DesktopChatScopeContent(
                            scope = scope,
                            lanPeers = lanPeers,
                            selectedDirectPeer = selectedDirectPeer,
                            rememberedPeers = rememberedChatPeers.toList(),
                            onSelectDirectPeer = { activateConversation(DesktopChatScope.DIRECT, it) },
                            globalLanJoined = isGlobalLanJoined,
                            draft = chatDraftText,
                            onDraftChange = { chatDraftText = it; rememberCurrentDraft() },
                            attachmentPath = chatAttachmentPathText,
                            onChooseAttachment = { chooseFilePath(chatAttachmentPathText, window)?.let { selectChatAttachment(File(it), desktopCopy("Archivo adjunto", "Attachment")) } },
                            onClearAttachment = {
                                chatAttachmentPathText = ""
                                rememberCurrentDraft()
                                if (activeChatCancellation == null) messageStatus = desktopCopy("Adjunto quitado.", "Attachment removed.")
                                else notice = desktopCopy("Adjunto quitado del borrador. El envío actual continúa.", "Attachment removed from draft. Your current transfer continues.")
                            },
                            messages = chatMessages,
                            status = messageStatus,
                            messagePhase = messagePhase,
                            discoveryStatus = lanDiscoveryStatus,
                            discoveryPhase = lanDiscoveryPhase,
                            onRefreshLan = { refreshLanPeers() },
                            onSend = { sendChatMessage(it) },
                            autoDownloadChannelFiles = autoDownloadChannelFiles,
                            onAutoDownloadChannelFilesChange = {
                                autoDownloadChannelFiles = it
                                if (!it) {
                                    channelRequests.cancelAutomatic()
                                    channelRequestStatuses = channelRequests.snapshot()
                                    startNextChannelFileRequest()
                                }
                            },
                            onDownloadChannelFileOffer = { sendChannelFileOfferRequest(it) },
                            credentialsReady = tokenError == null && pinError == null,
                            unreadCounts = unreadConversations,
                            messageBusy = activeChatCancellation != null,
                            onCancelSend = {
                                messagePhase = DesktopTaskPhase.STOPPING
                                messageStatus = desktopCopy("Cancelando el envío del chat…", "Canceling chat transfer…")
                                chatSends.cancel()
                            },
                            receiverActive = channelReceiverActive(),
                            onOpenReceive = onOpenReceive,
                            channelRequestStatuses = channelRequestStatuses,
                            connectionIssue = portError ?: retriesError
                        )
                    },
                    activityContent = { modifier ->
                        DesktopEventsPanel(logs, logListState, { logs.clear() }, modifier)
                    },
                    flashVisible = showFlash,
                    flashContent = {
                        DesktopFlashPanel(
                            controller = flashController,
                            isFileDragActive = isFileDragActive,
                            deviceName = deviceLabelText,
                            localAddresses = localNetworkEndpoints.map { it.address },
                            interfaceLabels = localNetworkEndpoints.associate { it.address to it.label },
                            onBack = actions.onLeaveFlash,
                            onChooseFile = {
                                val current = flashController.state.selectedFile?.absolutePath.orEmpty()
                                flashController.chooseFiles(chooseFilePaths(current, window,
                                    title = flashCopy("Elige archivos para compartir", "Choose files to share"),
                                    approveLabel = flashCopy("Agregar archivos", "Add files")).map(::File))
                            },
                            onChooseDirectory = {
                                chooseDirectoryPath(flashController.state.directory.absolutePath, window,
                                    title = flashCopy("Dónde guardar lo recibido", "Where to save received items"),
                                    approveLabel = flashCopy("Usar esta carpeta", "Use this folder"))?.let { flashController.chooseDirectory(File(it)) }
                            }
                        )
                    }
                )
                DesktopFlashApprovalHost(flashController)
                if (showCloseDialog) {
                    DesktopCloseConfirmationDialog(
                        busy = hasWorkInProgress(),
                        hasUnsentText = hasUnsentText(),
                        onContinue = { showCloseDialog = false },
                        onExit = {
                            stopDesktopOperationsForExit()
                            savePreferences()
                            exitApplication()
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun DesktopCloseConfirmationDialog(
    onContinue: () -> Unit, onExit: () -> Unit, busy: Boolean = true, hasUnsentText: Boolean = false
) {
    val title = when {
        busy -> desktopCopy("Hay una transferencia o solicitud en curso", "A transfer or request is in progress")
        hasUnsentText -> desktopCopy("Hay texto sin enviar", "You have unsent text")
        else -> desktopCopy("¿Salir de Qetara?", "Quit Qetara?")
    }
    val detail = buildList {
        if (busy) add(desktopCopy("Al salir se detendrán los envíos, las solicitudes pendientes del canal, la recepción y Flash.", "Quitting stops outgoing transfers, pending channel requests, receiving and Flash."))
        if (hasUnsentText) add(desktopCopy("El texto sin enviar en Mensajes y Flash se perderá al salir.", "Quitting discards unsent text in Messages and Flash."))
        add(desktopCopy("Los archivos ya recibidos se conservan.", "Files already received will be kept."))
    }.joinToString(" ")
    androidx.compose.material.AlertDialog(
        onDismissRequest = onContinue,
        title = { Text(title) }, text = { Text(detail) },
        confirmButton = { TextButton(onClick = onExit) {
            Text(when { hasUnsentText -> desktopCopy("Descartar y salir", "Discard and quit"); busy -> desktopCopy("Salir y detener", "Stop and quit"); else -> desktopCopy("Salir", "Quit") })
        } },
        dismissButton = { TextButton(onClick = onContinue) { Text(desktopCopy("Seguir en Qetara", "Stay in Qetara")) } }
    )
}

private fun openDeveloperGithub() {
    check(Desktop.isDesktopSupported()) { desktopCopy("El navegador no está disponible.", "Browser unavailable.") }
    val desktop = Desktop.getDesktop()
    check(desktop.isSupported(Desktop.Action.BROWSE)) { desktopCopy("El navegador no está disponible.", "Browser unavailable.") }
    desktop.browse(URI(DEVELOPER_GITHUB_URL))
}

@Composable
internal fun DesktopLanPeerRow(
    peer: DesktopLanPeer,
    selected: Boolean,
    onClick: (() -> Unit)?,
    compact: Boolean = false,
    unreadCount: Int = 0,
    enabled: Boolean = true
) {
    val foreground = if (selected) qetaraTeal else qetaraInk
    val background = if (selected) qetaraMist else qetaraCanvasElevated
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 44.dp else 60.dp)
            .then(if (onClick != null) {
                Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                    .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            } else Modifier),
        shape = qetaraPanelShape,
        color = background,
        border = BorderStroke(1.dp, if (selected) qetaraTeal.copy(alpha = .5f) else qetaraLine),
        elevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(7.dp),
                shape = RoundedCornerShape(50),
                color = if (peer.sessionActive) qetaraTeal else MaterialTheme.colors.onSurface.copy(alpha = 0.32f),
                elevation = 0.dp
            ) {}
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    peer.label.ifBlank { peer.ip },
                    style = MaterialTheme.typography.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        peer.ip + if (!peer.sessionActive) desktopCopy(" · sin conexión", " · offline") else "",
                        style = MaterialTheme.typography.caption,
                        color = qetaraMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (unreadCount > 0) {
                Text(desktopCopy(if (unreadCount == 1) "1 nuevo" else "$unreadCount nuevos", "$unreadCount new"), style = MaterialTheme.typography.caption, fontWeight = FontWeight.Bold, color = qetaraTeal)
            }
            if (peer.globalLanJoined) {
                Text(
                    desktopCopy("Canal", "Channel"),
                    style = MaterialTheme.typography.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = qetaraTeal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QetaraDesktopHeader(
    localIpLabel: String,
    localIpToCopy: String?,
    protocolLabel: String,
    onCopyLocalIp: (String) -> Unit
) {
    val ipLineModifier = if (localIpToCopy != null) {
        Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable { onCopyLocalIp(localIpToCopy) }
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(width = 88.dp, height = 84.dp),
            contentAlignment = Alignment.Center
        ) {
            QetaraLogoMark(
                modifier = Modifier.size(88.dp),
                color = qetaraInk,
                fillRatio = 0.78f
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                "Qetara PC",
                style = MaterialTheme.typography.h5,
                fontWeight = FontWeight.Bold,
                color = qetaraInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Transferencia segura entre PCs y Android",
                style = MaterialTheme.typography.body2,
                color = qetaraInk.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "IP local $localIpLabel",
                modifier = ipLineModifier,
                style = MaterialTheme.typography.body2,
                fontWeight = FontWeight.SemiBold,
                color = qetaraTeal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                protocolLabel,
                style = MaterialTheme.typography.caption,
                fontFamily = FontFamily.Monospace,
                color = qetaraInk.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DesktopCompactSessionBlock(
    tokenText: String,
    onTokenChange: (String) -> Unit,
    tokenHasError: Boolean,
    pinText: String,
    onPinChange: (String) -> Unit,
    pinHasError: Boolean,
    deviceLabelText: String,
    onDeviceLabelChange: (String) -> Unit,
    credentialsLabel: String,
    allowCredentialsShare: Boolean,
    onAllowCredentialsShareChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = qetaraPanelShape,
        color = qetaraCanvasElevated,
        contentColor = qetaraInk,
        border = BorderStroke(1.dp, qetaraPanelBorder.copy(alpha = 0.84f)),
        elevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                "Sesión segura",
                style = MaterialTheme.typography.subtitle1,
                fontWeight = FontWeight.SemiBold,
                color = qetaraInk
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tokenText,
                    onValueChange = onTokenChange,
                    label = { Text("Token") },
                    singleLine = true,
                    isError = tokenHasError,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pinText,
                    onValueChange = onPinChange,
                    label = { Text("PIN") },
                    singleLine = true,
                    isError = pinHasError,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = deviceLabelText,
                    onValueChange = onDeviceLabelChange,
                    label = { Text("Nombre del dispositivo") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                DesktopInfoPill("Estado", credentialsLabel, qetaraMist)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = allowCredentialsShare,
                    onCheckedChange = onAllowCredentialsShareChange
                )
                Text(
                    "Compartir token/PIN",
                    style = MaterialTheme.typography.body2,
                    color = qetaraInk.copy(alpha = 0.82f)
                )
            }
        }
    }
}

@Composable
internal fun DesktopFileDropZone(
    filePath: String,
    isDragActive: Boolean,
    onChooseFile: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val selectedFile = filePath.trim().takeIf { it.isNotBlank() }?.let(::File)
    val hasFile = selectedFile != null
    val borderColor = when {
        isDragActive -> qetaraTeal
        hasFile -> qetaraTeal.copy(alpha = 0.72f)
        else -> qetaraPanelBorder.copy(alpha = 0.9f)
    }
    val backgroundColor = when {
        isDragActive -> Color(0xFFDDEFEA)
        hasFile -> qetaraMist
        else -> Color(0xFFF7FAF9)
    }
    val headline = when {
        isDragActive -> desktopCopy("Suelta tus archivos aquí", "Drop files here")
        hasFile -> desktopCopy("Archivos seleccionados", "Selected files")
        else -> desktopCopy("Arrastra tus archivos aquí", "Drag files here")
    }
    val detail = when {
        hasFile -> desktopCopy("Haz clic para añadir archivos", "Click to add files")
        else -> desktopCopy("O haz clic para elegir varios archivos", "Or click to select several files")
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (hasFile) 80.dp else 126.dp)
            .clickable(enabled = enabled, onClickLabel = desktopCopy("Elegir archivos para compartir", "Choose files to share"), role = Role.Button, onClick = onChooseFile)
            .pointerHoverIcon(PointerIcon.Hand)
            .qetaraDashedBorder(borderColor),
        shape = qetaraPanelShape,
        color = backgroundColor,
        elevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            FileUploadGlyph(
                modifier = Modifier.size(if (hasFile) 22.dp else 30.dp),
                color = if (isDragActive) qetaraTeal else qetaraInk
            )
            Text(
                headline,
                modifier = Modifier.padding(top = 5.dp),
                style = MaterialTheme.typography.body1,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                detail,
                style = MaterialTheme.typography.caption,
                color = qetaraMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun Modifier.qetaraDashedBorder(color: Color): Modifier = drawWithContent {
    drawContent()
    val strokeWidth = 1.4.dp.toPx()
    val dash = 7.dp.toPx()
    val gap = 5.dp.toPx()
    val canvasSize = size
    drawRoundRect(
        color = color,
        topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
        size = Size(canvasSize.width - strokeWidth, canvasSize.height - strokeWidth),
        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
        )
    )
}

@Composable
private fun FileUploadGlyph(
    modifier: Modifier = Modifier,
    color: Color = qetaraInk
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val left = width * 0.25f
        val top = height * 0.08f
        val right = width * 0.75f
        val bottom = height * 0.88f
        val fold = width * 0.16f
        val documentPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(left, top)
            lineTo(right - fold, top)
            lineTo(right, top + fold)
            lineTo(right, bottom)
            lineTo(left, bottom)
            close()
        }
        val foldPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(right - fold, top)
            lineTo(right, top + fold)
            lineTo(right - fold, top + fold)
            close()
        }
        drawPath(documentPath, color)
        drawPath(foldPath, qetaraCanvasElevated.copy(alpha = 0.9f))
        val strokeWidth = 3.2.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(width * 0.5f, height * 0.35f),
            end = Offset(width * 0.5f, height * 0.66f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(width * 0.5f, height * 0.35f),
            end = Offset(width * 0.39f, height * 0.48f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(width * 0.5f, height * 0.35f),
            end = Offset(width * 0.61f, height * 0.48f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun DesktopInfoPill(
    label: String,
    value: String,
    surfaceColor: Color
) {
    Surface(
        modifier = Modifier.widthIn(min = 88.dp),
        shape = qetaraPanelShape,
        color = surfaceColor,
        contentColor = qetaraInk,
        elevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.overline,
                color = qetaraInk.copy(alpha = 0.58f),
                maxLines = 1
            )
            Text(
                value,
                style = MaterialTheme.typography.caption,
                fontWeight = FontWeight.Bold,
                color = qetaraInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DesktopEventsPanel(
    logs: List<DesktopLogEntry>,
    logListState: LazyListState,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    floatingContent: (@Composable () -> Unit)? = null,
    floatingActions: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = qetaraPanelShape,
        color = MaterialTheme.colors.surface,
        border = BorderStroke(1.dp, qetaraPanelBorder),
        elevation = 1.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            desktopCopy("Actividad de esta sesión", "Session activity"),
                            style = MaterialTheme.typography.h6,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            desktopCopy("${logs.size} registros", "${logs.size} entries"),
                            style = MaterialTheme.typography.caption,
                            color = qetaraMuted
                        )
                    }
                    TextButton(
                        onClick = onClear,
                        enabled = logs.isNotEmpty()
                    ) {
                        Text(desktopCopy("Limpiar", "Clear"))
                    }
                }
                Divider(color = qetaraPanelBorder)
                if (logs.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds(),
                        shape = qetaraPanelShape,
                        color = qetaraSubtleSurface,
                        border = BorderStroke(1.dp, qetaraPanelBorder),
                        elevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            QetaraLogoMark(
                                modifier = Modifier.size(38.dp),
                                color = qetaraInk.copy(alpha = 0.18f)
                            )
                            Text(
                                desktopCopy("Sin eventos aún.", "No activity yet."),
                                style = MaterialTheme.typography.body2,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colors.onSurface.copy(alpha = 0.72f)
                            )
                            Text(
                                desktopCopy("Inicia el receptor o envía un archivo para ver la actividad.", "Start receiving or send a file to see activity."),
                                style = MaterialTheme.typography.caption,
                                color = qetaraMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds(),
                        state = logListState,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs) { entry ->
                            val entrySurface = if (entry.isError) Color(0xFFFFF5F5) else qetaraSubtleSurface
                            val entryBorder = if (entry.isError) Color(0xFFF0B8BE) else qetaraPanelBorder
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = qetaraPanelShape,
                                color = entrySurface,
                                border = BorderStroke(1.dp, entryBorder),
                                elevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "${entry.timestamp}  ${entry.level}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.caption,
                                        color = if (entry.isError) {
                                            MaterialTheme.colors.error
                                        } else {
                                            qetaraMuted
                                        }
                                    )
                                    Text(
                                        entry.message,
                                        style = MaterialTheme.typography.body2
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (floatingContent != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 68.dp, bottom = 28.dp)
                ) {
                    floatingContent()
                }
            }
            if (floatingActions != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 28.dp)
                ) {
                    floatingActions()
                }
            }
        }
    }
}

@Composable
private fun DesktopSection(
    title: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    headerActions: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = qetaraPanelShape,
        color = MaterialTheme.colors.surface,
        border = BorderStroke(1.dp, qetaraPanelBorder),
        elevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .width(4.dp)
                        .height(30.dp),
                    shape = RoundedCornerShape(2.dp),
                    color = accentColor,
                    elevation = 0.dp
                ) {}
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.subtitle1,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.caption,
                        color = qetaraMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (headerActions != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        headerActions()
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun DesktopStatusBar(
    items: List<DesktopStatusItemUi>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp),
        shape = qetaraPanelShape,
        color = qetaraMist.copy(alpha = 0.72f),
        contentColor = qetaraInk,
        border = BorderStroke(1.dp, qetaraPanelBorder.copy(alpha = 0.64f)),
        elevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                DesktopStatusInlineItem(
                    item = item,
                    modifier = Modifier.weight(1f)
                )
                if (index < items.lastIndex) {
                    Divider(
                        color = qetaraPanelBorder.copy(alpha = 0.72f),
                        modifier = Modifier
                            .height(28.dp)
                            .width(1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopStatusInlineItem(
    item: DesktopStatusItemUi,
    modifier: Modifier = Modifier
) {
    val palette = desktopPhasePalette(item.phase)
    Row(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(8.dp),
            shape = RoundedCornerShape(50),
            color = palette.foreground,
            elevation = 0.dp
        ) {}
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                item.title,
                style = MaterialTheme.typography.caption,
                fontWeight = FontWeight.Bold,
                color = qetaraInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                item.detail,
                style = MaterialTheme.typography.caption,
                color = qetaraInk.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class DesktopPhasePalette(
    val background: Color,
    val foreground: Color,
    val border: Color
)

private data class DesktopStatusItemUi(
    val title: String,
    val detail: String,
    val phase: DesktopTaskPhase
)

private fun desktopPhasePalette(phase: DesktopTaskPhase): DesktopPhasePalette = when (phase) {
    DesktopTaskPhase.RUNNING -> DesktopPhasePalette(
        background = Color(0xFFE0F2EF),
        foreground = Color(0xFF0F6B4D),
        border = Color(0xFF8DD5C7)
    )
    DesktopTaskPhase.STARTING,
    DesktopTaskPhase.STOPPING -> DesktopPhasePalette(
        background = Color(0xFFFFF4E5),
        foreground = Color(0xFF8A4B00),
        border = Color(0xFFFFC978)
    )
    DesktopTaskPhase.ERROR -> DesktopPhasePalette(
        background = Color(0xFFFFEBEE),
        foreground = Color(0xFFB3261E),
        border = Color(0xFFF1A2A8)
    )
    DesktopTaskPhase.IDLE -> DesktopPhasePalette(
        background = Color(0xFFEAF1F6),
        foreground = Color(0xFF3E5668),
        border = Color(0xFFC9D8E3)
    )
}

private fun chooseFilePath(current: String, owner: java.awt.Component): String? {
    val chooser = JFileChooser().apply { dialogTitle = desktopCopy("Elige un archivo para compartir", "Choose a file to share"); approveButtonText = desktopCopy("Elegir archivo", "Choose file") }
    val base = File(current)
    chooser.currentDirectory = when {
        base.exists() && base.isFile -> base.parentFile
        base.exists() && base.isDirectory -> base
        else -> File(System.getProperty("user.home"))
    }
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    return if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}

private fun chooseFilePaths(current: String, owner: java.awt.Component,
    title: String = desktopCopy("Elige archivos para compartir", "Choose files to share"), approveLabel: String = desktopCopy("Agregar archivos", "Add files")): List<String> {
    val chooser = JFileChooser().apply {
        dialogTitle = title
        approveButtonText = approveLabel
        isMultiSelectionEnabled = true
    }
    val base = File(current)
    chooser.currentDirectory = when {
        base.exists() && base.isFile -> base.parentFile
        base.exists() && base.isDirectory -> base
        else -> File(System.getProperty("user.home"))
    }
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    return if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFiles.map { it.absolutePath }
            .ifEmpty { listOfNotNull(chooser.selectedFile?.absolutePath) }
    } else {
        emptyList()
    }
}

private fun chooseDirectoryPath(current: String, owner: java.awt.Component,
    title: String = desktopCopy("Dónde guardar lo recibido", "Where to save received items"), approveLabel: String = desktopCopy("Usar esta carpeta", "Use this folder")): String? {
    val chooser = JFileChooser().apply { dialogTitle = title; approveButtonText = approveLabel }
    val base = File(current)
    chooser.currentDirectory = when {
        base.exists() && base.isDirectory -> base
        base.exists() && base.isFile -> base.parentFile
        else -> File(System.getProperty("user.home"))
    }
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    chooser.isAcceptAllFileFilterUsed = false
    return if (chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile?.absolutePath
    } else {
        null
    }
}

private fun runInteractiveShell(
    initialToken: String,
    initialPin: String,
    initialHost: String?,
    defaultPort: Int,
    retries: Int,
    clientId: String,
    clientLabel: String,
    localNoiseIdentity: NoiseStaticIdentity
) {
    var currentToken = initialToken
    var currentPin = initialPin
    var currentHost = initialHost

    println("Modo interactivo activo. Comandos: help, status, host <ip>, token <v>, pin <v>, send <ip> <archivo>, send <archivo>, exit")
    while (true) {
        print("wifidrop> ")
        val line = readLine() ?: break
        val parts = tokenizeCommandLine(line)
        if (parts.isEmpty()) continue

        when (parts.first().lowercase()) {
            "help" -> {
                println("help                         Muestra comandos")
                println("status                       Muestra configuración activa")
                println("host <ip>                    Fija host por defecto para send")
                println("token <TOKEN>                Actualiza token para envíos")
                println("pin <PIN6>                   Actualiza PIN para envíos")
                println("send <ip> <archivo>          Envía archivo al host indicado")
                println("send <archivo>               Envía al host por defecto")
                println("exit                         Cierra la app")
            }

            "status" -> {
                println("host=${currentHost ?: "(sin host)"} token=$currentToken pin=$currentPin port=$defaultPort retries=$retries")
            }

            "host" -> {
                if (parts.size < 2) {
                    println("Uso: host <ip>")
                } else {
                    currentHost = parts[1]
                    println("Host por defecto: $currentHost")
                }
            }

            "token" -> {
                if (parts.size < 2) {
                    println("Uso: token <TOKEN>")
                } else {
                    runCatching { requireValidToken(parts[1]) }
                        .onSuccess {
                            currentToken = it
                            println("Token actualizado.")
                        }
                        .onFailure { println("Token inválido: ${it.message}") }
                }
            }

            "pin" -> {
                if (parts.size < 2) {
                    println("Uso: pin <PIN6>")
                } else {
                    runCatching { requireValidPin(parts[1]) }
                        .onSuccess {
                            currentPin = it
                            println("PIN actualizado.")
                        }
                        .onFailure { println("PIN inválido: ${it.message}") }
                }
            }

            "send" -> {
                val resolved = resolveSendCommand(parts, currentHost)
                if (resolved == null) {
                    println("Uso: send <ip> <archivo>  o  send <archivo> (si ya definiste host)")
                    continue
                }

                val senderConfig = SenderConfig(
                    token = currentToken,
                    pin = currentPin,
                    targetHost = resolved.first,
                    port = defaultPort,
                    clientId = clientId,
                    clientLabel = clientLabel,
                    retries = retries,
                    localNoiseIdentity = localNoiseIdentity
                )

                runCatching {
                    sendFileToPeer(File(resolved.second), senderConfig)
                }.onSuccess {
                    println(it)
                    currentHost = resolved.first
                }.onFailure {
                    println("Falló envío: ${it.message ?: it::class.java.simpleName}")
                }
            }

            "exit", "quit" -> return
            else -> println("Comando no reconocido. Usa 'help'.")
        }
    }
}

private fun resolveSendCommand(parts: List<String>, defaultHost: String?): Pair<String, String>? {
    return when {
        parts.size >= 3 -> {
            val host = parts[1]
            val path = parts.subList(2, parts.size).joinToString(" ")
            host to path
        }

        parts.size == 2 && !defaultHost.isNullOrBlank() -> {
            defaultHost to parts[1]
        }

        else -> null
    }
}

private fun tokenizeCommandLine(line: String): List<String> {
    val tokenRegex = Regex("\"([^\"]*)\"|'([^']*)'|(\\S+)")
    return tokenRegex.findAll(line)
        .map { match ->
            match.groups[1]?.value
                ?: match.groups[2]?.value
                ?: match.groups[3]?.value
                ?: ""
        }
        .filter { it.isNotBlank() }
        .toList()
}

private fun runLocalE2eSelfTest(
    token: String,
    pin: String,
    localPeerId: String,
    localNoiseIdentity: NoiseStaticIdentity,
    baseOutputDir: File,
    defaultPort: Int
) {
    println("[SelfTest] Iniciando pruebas E2E locales...")
    val testRoot = File(baseOutputDir, "selftest_${System.currentTimeMillis()}").apply { mkdirs() }
    val receiveDir = File(testRoot, "receive").apply { mkdirs() }
    val payload = File(testRoot, "payload.bin")
    generateRandomFile(payload, 2 * 1024 * 1024 + 257)

    val loopback = InetAddress.getByName("127.0.0.1")
    val port = findFreePort(loopback, preferred = defaultPort + 1)
    val receiverConfig = ReceiverConfig(
        token = token,
        pin = pin,
        outputDir = receiveDir,
        port = port,
        deviceLabel = "SelfTestPC",
        sessionDurationMs = 30 * 60_000L,
        allowCredentialsShare = false,
        localPeerId = localPeerId,
        bindAddress = loopback
    )
    val ready = CountDownLatch(1)
    val receiver = PcReceiverServer(receiverConfig, localNoiseIdentity, onReady = { ready.countDown() })
    val receiverThread = Thread {
        receiver.runBlocking()
    }.apply {
        isDaemon = true
        name = "wifidrop-selftest-receiver"
        start()
    }

    val senderConfig = SenderConfig(
        token = token,
        pin = pin,
        targetHost = "127.0.0.1",
        port = port,
        clientId = localPeerId,
        clientLabel = "SelfTestClient",
        retries = 3,
        localNoiseIdentity = localNoiseIdentity
    )

    try {
        check(ready.await(5, TimeUnit.SECONDS)) { "El receptor de prueba no se inició" }
        println("[SelfTest] Caso 1: envío completo + validación hash")
        sendFileToPeer(payload, senderConfig)
        val expectedHash = sha256OfFile(payload)
        val received1 = latestReceivedFile(receiveDir)
            ?: error("Caso 1 fallido: no se encontró archivo recibido")
        check(sha256OfFile(received1) == expectedHash) {
            "Caso 1 fallido: hash no coincide"
        }
        println("[SelfTest] Caso 1 OK")

        println("[SelfTest] Caso 2: resume desde parcial + hash")
        received1.delete()
        val partialDir = File(receiveDir, ".partial").apply { mkdirs() }
        val partial = partialFileFor(
            partialDir = partialDir,
            incomingName = sanitizeFileName(payload.name),
            totalBytes = payload.length(),
            expectedHash = expectedHash
        )
        val expectedOffset = (payload.length() * 35L) / 100L
        writeFirstBytes(source = payload, target = partial, bytes = expectedOffset)
        var firstOffset: Long? = null
        sendFileToPeer(payload, senderConfig) { sent, _ -> if (firstOffset == null) firstOffset = sent }
        check(firstOffset == expectedOffset) { "La transferencia no se reanudó desde el punto esperado" }
        val received2 = latestReceivedFile(receiveDir)
            ?: error("Caso 2 fallido: no se encontró archivo recibido")
        check(sha256OfFile(received2) == expectedHash) {
            "Caso 2 fallido: hash no coincide tras resume"
        }
        println("[SelfTest] Caso 2 OK")
        println("[SelfTest] Completado en: ${testRoot.absolutePath}")
    } finally {
        receiver.stop()
        receiverThread.join(2_000)
    }
}

private fun writeFirstBytes(source: File, target: File, bytes: Long) {
    val targetBytes = bytes.coerceAtLeast(1L)
    FileInputStream(source).use { input ->
        FileOutputStream(target).use { output ->
            val buffer = ByteArray(64 * 1024)
            var remaining = targetBytes
            while (remaining > 0) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read <= 0) break
                output.write(buffer, 0, read)
                remaining -= read
            }
            output.flush()
            output.fd.sync()
        }
    }
}

private fun generateRandomFile(file: File, sizeBytes: Int) {
    FileOutputStream(file).use { output ->
        val buffer = ByteArray(64 * 1024)
        var written = 0
        while (written < sizeBytes) {
            Random.nextBytes(buffer)
            val chunk = minOf(buffer.size, sizeBytes - written)
            output.write(buffer, 0, chunk)
            written += chunk
        }
        output.flush()
        output.fd.sync()
    }
}

private fun latestReceivedFile(dir: File): File? {
    return dir.listFiles()
        ?.filter { it.isFile }
        ?.maxByOrNull { it.lastModified() }
}

private fun findFreePort(address: InetAddress, preferred: Int? = null): Int {
    if (preferred != null) {
        runCatching {
            ServerSocket().use { socket ->
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(address, preferred))
                return preferred
            }
        }
    }
    ServerSocket(0, 1, address).use { socket ->
        return socket.localPort
    }
}

private fun uniqueDestination(dir: File, name: String): File {
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "")
    var candidate = File(dir, name)
    var i = 1
    while (candidate.exists()) {
        val nextName = if (ext.isBlank()) "$base ($i)" else "$base ($i).$ext"
        candidate = File(dir, nextName)
        i++
    }
    return candidate
}

private fun configureSocket(socket: Socket) {
    socket.tcpNoDelay = true
    socket.keepAlive = true
}

private fun readEnvelope(input: DataInputStream): Envelope {
    val magic = input.readInt()
    require(magic == PROTOCOL_MAGIC) { "protocolo no valido" }
    val version = input.readInt()
    require(version == PROTOCOL_VERSION) { "version no compatible: $version" }

    val packetType = input.readInt()
    val clientId = sanitizeClientId(input.readUTF())
    val clientLabel = sanitizePeerLabel(input.readUTF())
    val clientNonce = input.readUTF().take(64)

    return Envelope(
        packetType = packetType,
        clientId = clientId,
        clientLabel = clientLabel,
        clientNonce = clientNonce
    )
}

private data class Challenge(
    val serverNonce: String,
    val expiresAtMs: Long
)

private fun <T> withRetry(
    attempts: Int = 3,
    baseDelayMs: Long = 350,
    block: () -> T
): T {
    var last: Exception? = null
    repeat(attempts) { index ->
        try {
            return block()
        } catch (e: Exception) {
            last = e
            val isLast = index == attempts - 1
            if (isLast || !isRetryable(e)) throw e
            Thread.sleep(baseDelayMs * (index + 1L))
        }
    }
    throw last ?: IllegalStateException("fallo de red desconocido")
}

private fun isRetryable(error: Throwable): Boolean {
    return error is SocketTimeoutException ||
        error is SocketException ||
        error is EOFException
}

private fun writeClientEnvelope(
    output: DataOutputStream,
    packetType: Int,
    clientId: String,
    clientLabel: String,
    clientNonce: String
) {
    output.writeInt(PROTOCOL_MAGIC)
    output.writeInt(PROTOCOL_VERSION)
    output.writeInt(packetType)
    output.writeUTF(clientId)
    output.writeUTF(clientLabel)
    output.writeUTF(clientNonce.take(64))
    output.flush()
}

private fun readChallengeOrFailure(input: DataInputStream): Challenge {
    val magic = input.readInt()
    require(magic == PROTOCOL_MAGIC) { "respuesta inválida (magic)" }
    val version = input.readInt()
    require(version == PROTOCOL_VERSION) { "respuesta inválida (version)" }

    return when (val packetType = input.readInt()) {
        PACKET_CHALLENGE -> {
            val nonce = input.readUTF()
            val expiresAt = input.readLong()
            if (System.currentTimeMillis() >= expiresAt) {
                throw IllegalStateException("sesión expirada en host")
            }
            Challenge(serverNonce = nonce, expiresAtMs = expiresAt)
        }

        PACKET_RESULT -> {
            val ok = input.readBoolean()
            val message = input.readUTF()
            if (!ok) throw IllegalStateException(message)
            throw IllegalStateException("respuesta inesperada")
        }

        else -> throw IllegalStateException("respuesta inválida (packet=$packetType)")
    }
}

private fun readSecureResult(channel: SecureChannel): Pair<Boolean, String> {
    val frame = channel.readFrameInput()
    val frameType = frame.readInt()
    require(frameType == SECURE_FRAME_RESULT) { "frame RESULT inválido" }
    val ok = frame.readBoolean()
    val message = frame.readUTF().take(200)
    return ok to message
}

private fun readResumeOffset(channel: SecureChannel, totalBytes: Long): Long {
    val frame = channel.readFrameInput()
    val frameType = frame.readInt()
    if (frameType == SECURE_FRAME_RESULT) {
        frame.readBoolean()
        throw IllegalStateException("El receptor no pudo preparar el archivo: " + frame.readUTF())
    }
    require(frameType == SECURE_FRAME_FILE_RESUME) { "frame FILE_RESUME inválido" }
    val requested = frame.readLong()
    return requireValidResumeOffset(requested, totalBytes)
}

private fun skipExactly(input: InputStream, bytesToSkip: Long) {
    if (bytesToSkip <= 0L) return
    var remaining = bytesToSkip
    val buffer = ByteArray(32 * 1024)
    while (remaining > 0L) {
        val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
        if (read < 0) {
            throw EOFException("No se pudo reanudar: faltan bytes por saltar")
        }
        remaining -= read
    }
}

private fun writeChallengePacket(
    output: DataOutputStream,
    serverNonce: String,
    expiresAtMs: Long
) {
    output.writeInt(PROTOCOL_MAGIC)
    output.writeInt(PROTOCOL_VERSION)
    output.writeInt(PACKET_CHALLENGE)
    output.writeUTF(serverNonce.take(64))
    output.writeLong(expiresAtMs)
    output.flush()
}

private fun writeResultPacket(
    output: DataOutputStream,
    ok: Boolean,
    messageRaw: String
) {
    output.writeInt(PROTOCOL_MAGIC)
    output.writeInt(PROTOCOL_VERSION)
    output.writeInt(PACKET_RESULT)
    output.writeBoolean(ok)
    output.writeUTF(
        messageRaw
            .trim()
            .ifBlank { if (ok) "ok" else "error" }
            .take(200)
    )
    output.flush()
}

private fun writeCredentialsResponsePacket(
    output: DataOutputStream,
    token: String,
    pin: String,
    expiresAtMs: Long
) {
    output.writeInt(PROTOCOL_MAGIC)
    output.writeInt(PROTOCOL_VERSION)
    output.writeInt(PACKET_CREDENTIALS_RESPONSE)
    output.writeUTF(token)
    output.writeUTF(pin)
    output.writeLong(expiresAtMs)
    output.flush()
}

private fun writeDiscoveryResponsePacket(
    output: DataOutputStream,
    peerId: String,
    peerLabel: String,
    sessionActive: Boolean,
    trustedByHost: Boolean,
    globalLanJoined: Boolean
) {
    output.writeInt(PROTOCOL_MAGIC)
    output.writeInt(PROTOCOL_VERSION)
    output.writeInt(PACKET_DISCOVERY_RESPONSE)
    output.writeUTF(sanitizeClientId(peerId))
    output.writeUTF(sanitizePeerLabel(peerLabel))
    output.writeBoolean(sessionActive)
    output.writeBoolean(trustedByHost)
    output.writeBoolean(globalLanJoined)
    output.flush()
}

private fun writeSecureResult(
    channel: SecureChannel,
    ok: Boolean,
    messageRaw: String
) {
    channel.writeFrame { frame ->
        frame.writeInt(SECURE_FRAME_RESULT)
        frame.writeBoolean(ok)
        frame.writeUTF(
            messageRaw
                .trim()
                .ifBlank { if (ok) "ok" else "error" }
                .take(200)
        )
    }
}

private fun establishSecureChannel(
    input: DataInputStream,
    output: DataOutputStream,
    initiator: Boolean,
    token: String,
    pin: String,
    purpose: String,
    localIdentity: NoiseStaticIdentity
): SecureChannel {
    val role = if (initiator) HandshakeState.INITIATOR else HandshakeState.RESPONDER
    val handshake = HandshakeState(NOISE_PROTOCOL_WITH_PSK, role)
    try {
        handshake.localKeyPair?.let { local ->
            local.setPrivateKey(localIdentity.privateKey, 0)
        }

        val prologue = "$NOISE_PROLOGUE_PREFIX|$purpose".toByteArray(Charsets.UTF_8)
        handshake.setPrologue(prologue, 0, prologue.size)
        val psk = deriveNoisePsk(token, pin)
        handshake.setPreSharedKey(psk, 0, psk.size)

        handshake.start()

        val outMsg = ByteArray(NOISE_HANDSHAKE_MAX_FRAME)
        val emptyPayload = ByteArray(0)

        while (handshake.action != HandshakeState.SPLIT) {
            when (handshake.action) {
                HandshakeState.WRITE_MESSAGE -> {
                    val len = handshake.writeMessage(outMsg, 0, null, 0, 0)
                    output.writeInt(len)
                    output.write(outMsg, 0, len)
                    output.flush()
                }

                HandshakeState.READ_MESSAGE -> {
                    val len = input.readInt()
                    require(len in 1..NOISE_HANDSHAKE_MAX_FRAME) {
                        "frame handshake inválido: $len"
                    }
                    val inMsg = ByteArray(len)
                    input.readFully(inMsg)
                    handshake.readMessage(inMsg, 0, len, emptyPayload, 0)
                }

                else -> throw SecurityException("estado Noise inválido: ${handshake.action}")
            }
        }

        val pair = handshake.split()
        return SecureChannel(
            input = input,
            output = output,
            sender = pair.sender,
            receiver = pair.receiver
        )
    } finally {
        handshake.destroy()
    }
}

private fun deriveNoisePsk(token: String, pin: String): ByteArray {
    val material = "WIFIDROP_NOISE|$token|$pin".toByteArray(Charsets.UTF_8)
    return MessageDigest.getInstance("SHA-256").digest(material)
}

private fun writeResumeOffset(channel: SecureChannel, resumeOffset: Long) {
    val safeOffset = resumeOffset.coerceAtLeast(0L)
    channel.writeFrame { frame ->
        frame.writeInt(SECURE_FRAME_FILE_RESUME)
        frame.writeLong(safeOffset)
    }
}

private fun partialFileFor(
    partialDir: File,
    incomingName: String,
    totalBytes: Long,
    expectedHash: String
): File {
    val nameSeed = "$incomingName|$totalBytes|$expectedHash"
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(nameSeed.toByteArray(Charsets.UTF_8))
        .toHexLower()
        .take(24)
    val prefix = sanitizeFileName(incomingName).take(42).ifBlank { "file" }
    return File(partialDir, "${prefix}_${totalBytes}_$digest.part")
}

private fun sha256OfFile(file: File, cancellation: DesktopTransferCancellation? = null): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(64 * 1024)
    FileInputStream(file).use { input ->
        while (true) {
            cancellation?.throwIfCancelled()
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().toHexLower()
}

private fun moveFileAtomically(source: File, target: File) {
    if (source.renameTo(target)) return

    try {
        FileInputStream(source).use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output, 64 * 1024)
                output.flush()
                output.fd.sync()
            }
        }
    } catch (e: Exception) {
        target.delete()
        throw e
    }

    if (!source.delete()) {
        source.deleteOnExit()
    }
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return String.format("%.1f %s", value, units[unitIndex])
}
