package com.example.wifidrop

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.wifidrop.protocol.flash.FlashApproval
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashProgress
import com.example.wifidrop.protocol.flash.FlashState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

internal enum class FlashAndroidPhase { OFF, STARTING, ACTIVE, STOPPING }
internal enum class FlashResultKind { DELIVERED, RECEIVED, FAILED, CANCELLED }

/** Keep copy unresolved while the service survives an Activity language change. */
internal data class FlashText(
    val resourceId: Int = 0,
    val arguments: List<Any> = emptyList(),
    val quantity: Int? = null,
    val literal: String? = null
) {
    fun resolve(): String = literal ?: quantity?.let {
        appQuantityString(resourceId, it, *arguments.toTypedArray())
    } ?: appString(resourceId, *arguments.toTypedArray())

    @Composable
    fun localized(): String = literal ?: quantity?.let {
        pluralStringResource(resourceId, it, *arguments.toTypedArray())
    } ?: stringResource(resourceId, *arguments.toTypedArray())
}

internal fun flashText(@StringRes id: Int, vararg arguments: Any) =
    FlashText(resourceId = id, arguments = arguments.toList())

internal fun flashPlural(@PluralsRes id: Int, quantity: Int, vararg arguments: Any) =
    FlashText(resourceId = id, arguments = arguments.toList(), quantity = quantity)

internal data class FlashAndroidResult(
    val id: String,
    val fileName: String,
    val kind: FlashResultKind,
    val detailText: FlashText,
    val file: File? = null,
    val downloadUri: String? = null,
    val confirmationIssue: Boolean = false,
    val textBody: String? = null,
    // An offered text can fail before any verified body exists; this is not a receipt.
    val isTextMessage: Boolean = textBody != null,
    val peer: FlashPeer? = null,
    val outgoing: Boolean = kind == FlashResultKind.DELIVERED,
    val occurredAtMs: Long = System.currentTimeMillis()
) {
    val detail: String get() = detailText.resolve()
    val labelText: FlashText get() = when {
        isTextMessage -> flashText(R.string.flash_text_message)
        fileName.isEmpty() -> flashText(R.string.flash_file)
        else -> FlashText(literal = fileName)
    }

    constructor(id: String, fileName: String, kind: FlashResultKind, detail: String,
                file: File? = null, downloadUri: String? = null, confirmationIssue: Boolean = false,
                textBody: String? = null, isTextMessage: Boolean = textBody != null) :
        this(id, fileName, kind, FlashText(literal = detail), file, downloadUri, confirmationIssue, textBody, isTextMessage)
}

internal data class FlashAndroidState(
    val phase: FlashAndroidPhase = FlashAndroidPhase.OFF,
    val engine: FlashState? = null,
    val statusText: FlashText = flashText(R.string.flash_off),
    val importing: Boolean = false,
    val textDraft: String = "",
    val draftRevision: Long = 0,
    val confirmedOperationId: String? = null,
    val sendingText: Boolean = false,
    val selectedFiles: List<File> = emptyList(),
    val selectedPeer: FlashPeer? = null,
    // Kept only for reviewing an unsent draft across local deactivation. Never used for sending.
    val retainedDestination: FlashPeer? = null,
    val progress: Map<String, FlashProgress> = emptyMap(),
    val results: List<FlashAndroidResult> = emptyList(),
    val localAddresses: List<String> = emptyList(),
    val vpnActive: Boolean = false,
    val deviceLabel: String = "Android"
) {
    val status: String get() = statusText.resolve()
    val active: Boolean get() = phase == FlashAndroidPhase.ACTIVE && engine?.active == true
    val selectedFile: File? get() = selectedFiles.firstOrNull()
    val draftDestination: FlashPeer? get() = if (textDraft.isNotEmpty() || selectedFiles.isNotEmpty()) {
        selectedPeer ?: retainedDestination
    } else null

    fun releaseDestination() = copy(selectedPeer = null, retainedDestination = draftDestination)

    constructor(phase: FlashAndroidPhase = FlashAndroidPhase.OFF, engine: FlashState? = null,
                status: String, importing: Boolean = false, textDraft: String = "", sendingText: Boolean = false,
                selectedFiles: List<File> = emptyList(),
                selectedPeer: FlashPeer? = null, progress: Map<String, FlashProgress> = emptyMap(),
                results: List<FlashAndroidResult> = emptyList(), localAddresses: List<String> = emptyList(),
                deviceLabel: String = "Android") :
        this(phase = phase, engine = engine, statusText = FlashText(literal = status), importing = importing,
            textDraft = textDraft, sendingText = sendingText, selectedFiles = selectedFiles, selectedPeer = selectedPeer,
            progress = progress, results = results, localAddresses = localAddresses, deviceLabel = deviceLabel)
}

/** Process-only state. Opening Flash or recreating its Activity never starts a receiver. */
internal object FlashAndroidRuntime {
    private val mutable = MutableStateFlow(FlashAndroidState())
    val state = mutable.asStateFlow()
    fun update(transform: (FlashAndroidState) -> FlashAndroidState) = mutable.update(transform)
}

/** A late worker may not publish UI state or an approval into a later activation. */
internal class FlashAndroidSessionFence {
    private var generation = 0L
    private var active = false

    @Synchronized fun activate(): Long {
        generation++
        active = true
        return generation
    }

    @Synchronized fun close() {
        active = false
        generation++
    }

    @Synchronized fun accepts(ticket: Long): Boolean = active && ticket == generation
}

internal fun FlashPeer.sameDestination(other: FlashPeer?): Boolean =
    other != null && id == other.id && address == other.address && port == other.port

internal fun List<FlashAndroidResult>.forDestination(peer: FlashPeer?): List<FlashAndroidResult> =
    if (peer == null) this else filter { peer.sameDestination(it.peer) }

/** Search only the displayed session results. File contents are never opened or indexed. */
internal fun List<FlashAndroidResult>.matchingFlashResults(query: String): List<FlashAndroidResult> {
    val needle = normalizeLibrarySearch(query.trim())
    if (needle.isEmpty()) return this
    return filter { result ->
        listOfNotNull(result.textBody, result.fileName.takeUnless { result.isTextMessage },
            result.peer?.label, result.peer?.address).any { normalizeLibrarySearch(it).contains(needle) }
    }
}

internal fun FlashAndroidState.needsDestinationConfirmation(next: FlashPeer): Boolean =
    draftDestination?.let { !next.sameDestination(it) } == true

internal fun FlashAndroidState.selectFlashDestination(
    peer: FlashPeer, nowMs: Long, confirmedFrom: FlashPeer? = null
): FlashAndroidState {
    val snapshot = engine ?: return this
    if (!active || sendingText || importing || snapshot.operations.isNotEmpty() || snapshot.approvals.isNotEmpty() ||
        (confirmedFrom != null && !confirmedFrom.sameDestination(draftDestination)) ||
        (needsDestinationConfirmation(peer) && confirmedFrom == null)) return this
    val live = resolveSelectedFlashPeer(peer, snapshot.peers, nowMs)
        ?: return copy(statusText = flashText(R.string.flash_selected_device_unavailable))
    return copy(selectedPeer = live, retainedDestination = null, statusText = flashText(R.string.flash_active))
}

internal fun resolveSelectedFlashPeer(
    selection: FlashPeer?, peers: List<FlashPeer>, nowMs: Long
): FlashPeer? = selection?.let { selected ->
    peers.firstOrNull {
        it.sameDestination(selected) && it.expiresAtMs > nowMs
    }
}

internal fun canAnswerFlashApproval(
    active: Boolean, requestId: String, approvals: List<FlashApproval>, nowMs: Long
): Boolean = active && approvals.any { it.requestId == requestId && it.expiresAtMs > nowMs }

/** A later batch failure cannot undo a verified local receipt or a confirmed remote delivery. */
internal fun recordFlashFailure(
    results: List<FlashAndroidResult>, operationId: String, fileName: String, message: FlashText, cancelled: Boolean,
    textBody: String? = null, isTextMessage: Boolean = textBody != null,
    peer: FlashPeer? = null, outgoing: Boolean = textBody != null, unconfirmed: Boolean = false
): List<FlashAndroidResult> {
    if (results.any { it.id == operationId && it.kind == FlashResultKind.DELIVERED }) return results
    val received = results.firstOrNull { it.id == operationId && it.kind == FlashResultKind.RECEIVED }
    if (received != null) return results.map {
        if (it.id == operationId) it.copy(confirmationIssue = true,
            detailText = flashText(if (it.textBody != null) R.string.flash_text_received_unconfirmed
                else R.string.flash_received_unconfirmed)) else it
    }
    val result = FlashAndroidResult(operationId, fileName,
        if (cancelled) FlashResultKind.CANCELLED else FlashResultKind.FAILED, message,
        textBody = textBody, isTextMessage = isTextMessage, peer = peer, outgoing = outgoing,
        confirmationIssue = outgoing && unconfirmed)
    return (listOf(result) + results.filterNot { it.id == operationId }).take(20)
}

internal fun recordFlashFailure(
    results: List<FlashAndroidResult>, operationId: String, fileName: String, message: String, cancelled: Boolean,
    textBody: String? = null, isTextMessage: Boolean = textBody != null
): List<FlashAndroidResult> = recordFlashFailure(results, operationId, fileName, FlashText(literal = message), cancelled, textBody, isTextMessage)

internal fun FlashAndroidState.editDraft(text: String): FlashAndroidState =
    if (textDraft == text) this else copy(textDraft = text, draftRevision = draftRevision + 1,
        retainedDestination = retainedDestination.takeIf { text.isNotEmpty() || selectedFiles.isNotEmpty() })

/** A later edit can be byte-for-byte identical to the draft awaiting confirmation. */
internal fun FlashAndroidState.completeTextDraft(sentBody: String, sentRevision: Long): FlashAndroidState {
    val updated = if (draftRevision == sentRevision && textDraft == sentBody) editDraft("") else this
    return updated.copy(sendingText = false)
}
