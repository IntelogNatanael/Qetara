package com.example.wifidrop.pc

import java.io.File
import java.net.Socket
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal data class DesktopTransferEntry(
    val id: String,
    val timestamp: String,
    val fileName: String,
    val bytes: Long,
    val peer: String,
    val incoming: Boolean,
    val path: String? = null,
    val outcome: String = desktopCopy("Completado", "Completed")
)

internal fun mergeDesktopFileSelections(existing: List<File>, added: List<File>): List<File> =
    (existing + added).distinctBy { it.absoluteFile.normalize() }

/** Only remove an attachment from the draft; the source on disk is never changed. */
internal fun removeDesktopSelectedFile(files: List<File>, removed: File): List<File> =
    files.filterNot { it.absoluteFile.normalize() == removed.absoluteFile.normalize() }

/** A successful file transfer confirms reachability, not a new device identity or Canal state. */
internal fun desktopPeerAfterFileSent(
    peers: List<DesktopLanPeer>,
    host: String,
    nowMs: Long
): DesktopLanPeer = peers.firstOrNull { it.ip == host }?.copy(
    sessionActive = true, trustedByHost = true, lastSeenAtMs = nowMs
) ?: DesktopLanPeer(host, host, host, true, true, false, nowMs)

/** A manually entered host stays explicit. A chosen device is bound to its observed identity. */
internal fun desktopDestinationIssue(host: String, selected: DesktopLanPeer?, peers: List<DesktopLanPeer>): String? {
    if (host.isBlank()) return desktopCopy("Busca un equipo receptor o escribe su IP.", "Find a receiving device or enter its IP.")
    val id = selected?.let(::desktopConversationPeerId) ?: return null
    val current = peers.firstOrNull { it.ip == host }
    return when {
        current != null && desktopConversationPeerId(current) != id ->
            desktopCopy("La dirección ahora corresponde a otro equipo. Comprueba el destinatario y vuelve a elegirlo.", "This address now belongs to another device. Check the recipient and select it again.")
        peers.any { desktopConversationPeerId(it) == id && it.ip != host } ->
            desktopCopy("La dirección del equipo cambió. Vuelve a elegirlo.", "The device’s address changed. Select it again.")
        current?.sessionActive != true -> desktopCopy("El equipo elegido no está disponible. Vuelve a buscarlo o escribe una dirección.", "The selected device is unavailable. Search again or enter an address.")
        else -> null
    }
}

internal fun desktopTransferDestination(peers: List<DesktopLanPeer>, host: String): String =
    peers.firstOrNull { it.ip == host }?.label?.takeIf { it.isNotBlank() && it != host }
        ?.let { "$it ($host)" } ?: host

internal fun desktopFilePreparationStatus(file: File, index: Int, count: Int, destination: String): String {
    val prefix = if (count > 1) desktopCopy("Archivo ${index + 1} de $count · ", "File ${index + 1} of $count · ") else ""
    return desktopCopy("${prefix}Preparando ${file.name} y conectando con $destination…", "${prefix}Preparing ${file.name} and connecting to $destination…")
}

/** Keep the chosen destination visible when a discovered list is collapsed. */
internal fun desktopVisiblePeers(
    peers: List<DesktopLanPeer>,
    selectedIp: String,
    expanded: Boolean
): List<DesktopLanPeer> {
    if (expanded || peers.size <= 8) return peers
    val visible = peers.take(8)
    val selected = peers.firstOrNull { it.ip == selectedIp } ?: return visible
    return if (selected in visible) visible else visible.take(7) + selected
}

internal data class DesktopSendFeedback(val status: String, val nextIssue: String? = null)

internal enum class DesktopSendOutcome { COMPLETED, CANCELLED }

/** Preserve the result while also explaining why another send is unavailable. */
internal fun desktopSendFeedback(
    phase: DesktopTaskPhase,
    status: String,
    issues: List<String>,
    outcome: DesktopSendOutcome? = null
): DesktopSendFeedback {
    val busy = phase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)
    val nextIssue = issues.firstOrNull()
    return when {
        busy -> DesktopSendFeedback(status)
        phase == DesktopTaskPhase.ERROR || outcome != null -> DesktopSendFeedback(status, nextIssue?.takeUnless { it == status })
        else -> DesktopSendFeedback(nextIssue ?: status)
    }
}

/** Storage failures opening a local attachment need source-file guidance, not a save folder. */
internal fun actionableDesktopSendError(error: Throwable): String = when (error) {
    is java.io.FileNotFoundException, is java.nio.file.NoSuchFileException ->
        desktopCopy("No se pudo abrir uno de los archivos seleccionados. Comprueba que siga disponible y tengas permiso para leerlo, o quítalo de la selección.", "Could not open a selected file. Check that it’s still available and readable, or remove it from the selection.")
    is java.nio.file.AccessDeniedException ->
        desktopCopy("No se puede leer uno de los archivos seleccionados. Revisa sus permisos o quítalo de la selección.", "Could not read a selected file. Check its permissions or remove it from the selection.")
    is java.net.SocketTimeoutException -> desktopCopy("Se agotó la espera. Comprueba la conexión y si llegó el archivo. Si quedó incompleto, puedes reanudarlo.",
        "Connection timed out. Check the connection and whether the file arrived. You can resume an incomplete transfer.")
    else -> actionableDesktopError(error)
}

internal class DesktopTransferCancellation {
    private val cancelled = AtomicBoolean(false)
    private val socket = AtomicReference<Socket?>(null)
    val isCancelled: Boolean get() = cancelled.get()

    fun attach(value: Socket) {
        socket.set(value)
        if (cancelled.get()) {
            value.close()
            throwIfCancelled()
        }
    }

    fun cancel() {
        cancelled.set(true)
        runCatching { socket.getAndSet(null)?.close() }
    }

    fun throwIfCancelled() {
        if (cancelled.get()) throw CancellationException(desktopCopy("Transferencia cancelada", "Transfer canceled"))
    }
}

internal data class DesktopDeliveryFailure(val address: String, val part: String, val reason: String) {
    fun logLine() = "$address · $part · $reason"
}

internal fun actionableDesktopError(error: Throwable): String {
    val raw = error.message.orEmpty()
    return when {
        raw.contains("confirmacion_host_requerida") ->
            desktopCopy("Aprueba este equipo en el teléfono y vuelve a enviar. Compara antes la huella con Ajustes → Este equipo.", "Compare the fingerprint in Settings → This device. Approve this device on the phone and send again.")
        // Socket permissions describe network access, including ConnectException/BindException;
        // the same OS wording on a file exception must keep its storage guidance below.
        error is java.net.SocketException && (error is java.net.NoRouteToHostException ||
            listOf("Permission denied", "Access denied", "Operation not permitted", "denegado",
                "unreachable", "No route to host", "red inaccesible", "red no accesible")
                .any { raw.contains(it, ignoreCase = true) }) ->
            desktopCopy("La conexión con la red local está bloqueada o no tiene una ruta disponible. Comprueba que ambos equipos estén en la misma red y revisa si la VPN o el firewall permiten a Qetara acceder a la red local.", "No route to the local network. Check that both devices are on the same network and your VPN or firewall allows Qetara to use it.")
        error is java.net.BindException -> desktopCopy("El puerto está ocupado. Cierra otra instancia de Qetara o cambia el puerto en Ajustes.", "Port in use. Close another copy of Qetara or change the port in Settings.")
        error is java.net.UnknownHostException -> desktopCopy("No se encuentra ese equipo. Revisa la dirección o usa Buscar equipos.", "Device not found. Check the address or use Find devices.")
        error is java.net.ConnectException -> desktopCopy("El equipo no responde. Activa Recibir en el otro equipo y comprueba la misma red y puerto.", "No reply. Turn on receiving on the other device and check that the network and port match.")
        error is java.net.SocketTimeoutException -> desktopCopy("Se agotó la espera. Comprueba la conexión y si el envío llegó antes de repetirlo.", "Connection timed out. Check your connection and whether the delivery arrived before trying again.")
        raw.contains("auth", ignoreCase = true) || raw.contains("autentic", ignoreCase = true) ->
            desktopCopy("El código o PIN no coincide. Copia la sesión del equipo receptor y vuelve a intentar.", "The code or PIN doesn’t match. Copy the session details from the receiving device and try again.")
        raw.contains("espacio insuficiente", ignoreCase = true) ->
            desktopCopy("No hay espacio suficiente en el equipo receptor. Libera espacio allí o elige otra carpeta antes de intentar de nuevo.", "The receiving device is low on space. Free up space there or choose another folder and try again.")
        error is java.nio.file.AccessDeniedException || raw.contains("denegado", ignoreCase = true) || raw.contains("Permission denied", ignoreCase = true) ->
            desktopCopy("No se puede acceder a esa carpeta. Elige una carpeta donde tengas permiso para guardar archivos.", "Cannot access this folder. Choose a folder you can save to.")
        raw.contains("canal_no_unido") -> desktopCopy("El equipo no se ha unido al Canal Wi-Fi. Actívalo allí y vuelve a intentar.", "The other device hasn’t joined the Wi-Fi channel. Join it there and try again.")
        raw.contains("integridad", ignoreCase = true) || raw.contains("SHA-256", ignoreCase = true) ->
            desktopCopy("No se pudo verificar el archivo. Qetara descartó la copia dañada. Vuelve a enviarlo.", "The file failed verification. Qetara discarded the damaged copy. Send it again.")
        raw.contains("expir", ignoreCase = true) -> desktopCopy("La sesión terminó. Crea una nueva sesión en el equipo receptor.", "Session expired. Create a new session on the receiving device.")
        error is java.net.SocketException || error is java.io.EOFException ->
            desktopCopy("Se interrumpió la conexión. Comprueba que el receptor siga activo y vuelve a intentar.", "Connection interrupted. Check that the receiver is still on and try again.")
        raw.isNotBlank() -> raw
        else -> desktopCopy("No se pudo completar la operación. Revisa la conexión y vuelve a intentar.", "Could not finish. Check the connection and try again.")
    }
}

internal fun desktopMessagesForPeer(
    messages: List<DesktopChatEntry>,
    scope: DesktopChatScope,
    peerIp: String?,
    peerId: String? = null
): List<DesktopChatEntry> = messages.filter { entry ->
    entry.scope == scope && (scope == DesktopChatScope.GLOBAL_LAN ||
        if (!peerId.isNullOrBlank()) entry.peerId == peerId
        else entry.peerId == null && !peerIp.isNullOrBlank() && entry.peerAddress.split(',').any { it.trim() == peerIp })
}
