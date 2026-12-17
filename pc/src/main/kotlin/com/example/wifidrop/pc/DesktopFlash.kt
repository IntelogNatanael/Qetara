package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.wifidrop.protocol.flash.FLASH_PORT
import com.example.wifidrop.protocol.flash.FlashApproval
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashSearchPhase
import com.example.wifidrop.protocol.flash.FLASH_TEXT_MAX_BYTES
import com.example.wifidrop.protocol.flash.FLASH_MAX_BATCH_FILES
import kotlinx.coroutines.delay
import java.io.File

@Composable
private fun flashClock(active: Boolean): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        now = System.currentTimeMillis()
        while (active) { delay(500); now = System.currentTimeMillis() }
    }
    return now
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun DesktopFlashPanel(
    controller: DesktopFlashController,
    deviceName: String,
    localAddresses: List<String>,
    onBack: () -> Unit,
    onChooseFile: () -> Unit,
    onChooseDirectory: () -> Unit,
    modifier: Modifier = Modifier,
    isFileDragActive: Boolean = false,
    interfaceLabels: Map<String, String> = emptyMap(),
    reading: FlashReadingPosition = rememberFlashReadingPosition(controller.state)
) {
    val state = controller.state
    val now = flashClock(state.session.active)
    val peers = state.session.peers.filter { it.expiresAtMs > now }
    val selected = state.receiverSelection?.let { peers.liveMatch(it, now) }
    val transfer = state.transfers.firstOrNull { it.busy }
    val recent = remember(state.transfers) { state.transfers.asReversed().filterNot { it.busy } }
    val pageScroll = rememberScrollState()
    val editorFocus = remember { FocusRequester() }
    var editorFocusRequest by remember { mutableIntStateOf(0) }
    var selectingReceiver by remember { mutableStateOf(false) }
    var receiverForm by remember(controller, state.session.localId) { mutableStateOf(FlashReceiverForm()) }
    var sessionDetails by remember { mutableStateOf(false) }
    var reviewingFiles by remember { mutableStateOf(false) }
    var chatVisible by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchFromEditor by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(reading, reading.allDevices, query) { reading.list.requestScrollToItem(0) }
    var movingTo by remember { mutableStateOf<Pair<FlashPeer, FlashPeer>?>(null) }
    var openedEntryId by remember { mutableStateOf<String?>(null) }
    var confirmStop by remember { mutableStateOf(false) }
    var draftValue by remember(controller) { mutableStateOf(TextFieldValue(state.textDraft, TextRange(state.textDraft.length))) }
    var editorFocused by remember { mutableStateOf(false) }
    var retainedSelection by remember(controller) { mutableStateOf(draftValue.selection) }
    var enterHeld by remember { mutableStateOf(false) }
    var shortcutArmed by remember { mutableStateOf<Pair<FlashPeer, Long>?>(null) }
    var statusFeedback by remember(controller) { mutableStateOf<DesktopText?>(null) }
    val draftBytes = remember(state.textDraft) { state.textDraft.toByteArray(Charsets.UTF_8).size }
    val canEdit = state.session.active
    val welcome = !canEdit && !state.starting && !state.busy && !state.hasContent && state.transfers.isEmpty() && !searchOpen
    val canSubmit = canEdit && !state.busy && selected != null
    val canSendText = canSubmit && state.textDraft.isNotBlank() && draftBytes <= FLASH_TEXT_MAX_BYTES
    val inspection = rememberDesktopFilesInspection(state.selectedFiles, refreshEnabled = !state.busy)
    val unavailable = inspection.details?.firstOrNull { it.problem != null }?.file
    val tooManyFiles = state.selectedFiles.size > FLASH_MAX_BATCH_FILES
    val canSendFiles = canSubmit && !tooManyFiles && inspection.sendIssue == null
    val acceptingFileDrag = isFileDragActive && state.canAttachFiles
    val selectedBytes = inspection.details?.sumOf { it.bytes ?: 0L }
    val totalLabel = selectedBytes?.let { formatBytes(it) } ?: flashCopy("Comprobando…", "Checking…")
    val seconds = ((state.session.expiresAtMs - now).coerceAtLeast(0) + 999) / 1000
    val remaining = "%d:%02d".format(java.util.Locale.ROOT, seconds / 60, seconds % 60)
    val sendActions = desktopFlashSendActions(state.textDraft, state.selectedFiles.size)
    val hasText = sendActions == DesktopFlashSendActions.MESSAGE || sendActions == DesktopFlashSendActions.BOTH
    val hasFiles = state.selectedFiles.isNotEmpty()
    val nextStep = when {
        state.starting -> flashCopy("Activando Flash…", "Turning on Flash…")
        !state.session.active -> flashCopy("Activa Flash en ambos equipos conectados a la misma red.", "Turn on Flash on both devices on the same network.")
        selected == null && state.receiverSelection != null -> flashCopy("El receptor ya no está disponible. Vuelve a buscarlo o elige otro.", "Receiver unavailable. Search again or choose a different device.")
        selected == null -> flashCopy("Elige un receptor. Tu borrador y adjuntos se conservan.", "Choose a receiver. Your draft and attachments are kept.")
        !hasText && !hasFiles -> flashCopy("Escribe un mensaje o arrastra archivos a esta ventana.", "Write a message or drop files into this window.")
        sendActions == DesktopFlashSendActions.BOTH -> flashCopy("Mensaje y archivos se envían por separado. Verifica cada envío.", "Message and files are sent separately. Verify each transfer.")
        else -> flashCopy("Compara el código en ambos equipos antes de enviar.", "Compare the code on both devices before sending.")
    }
    LaunchedEffect(state.textDraft) {
        if (draftValue.text != state.textDraft) {
            draftValue = TextFieldValue(state.textDraft, TextRange(state.textDraft.length))
            retainedSelection = draftValue.selection
        }
    }
    // Compose collapses selection during blur. Retain the range from focused frames for
    // toolbar actions, including when Tab moves focus to the Paste button.
    val focusedSelection = if (editorFocused) draftValue.selection else null
    SideEffect {
        focusedSelection?.let { retainedSelection = it }
    }
    LaunchedEffect(state.statusText, state.statusRevision) {
        // Errors are shown directly while active. Never replay one as success feedback after a retry.
        statusFeedback = state.statusText.takeUnless { state.error }
        delay(6_000)
        statusFeedback = null
    }

    fun closeSearch() { searchOpen = false; searchFromEditor = false; query = "" }
    fun editMessage() {
        chatVisible = false
        closeSearch()
        editorFocusRequest++
    }
    fun findReceiver() {
        receiverForm = receiverForm.copy(manual = false)
        selectingReceiver = true
        controller.discover()
    }
    fun chooseReceiver(peer: FlashPeer) {
        val prior = controller.state.draftDestination
        if (prior != null && controller.state.requiresConfirmation(peer)) {
            movingTo = prior to peer
        } else if (controller.choosePeer(peer)) {
            selectingReceiver = false
            editMessage()
        } else findReceiver()
    }
    LaunchedEffect(state.draftDestination, movingTo) {
        val from = movingTo?.first ?: return@LaunchedEffect
        if (state.draftDestination?.sameFlashEndpoint(from) != true) movingTo = null
    }
    LaunchedEffect(state.session.active) {
        if (!state.session.active) {
            selectingReceiver = false
            movingTo = null
            confirmStop = false
        }
    }
    LaunchedEffect(acceptingFileDrag) { if (acceptingFileDrag) chatVisible = false }
    BoxWithConstraints(modifier.fillMaxSize().onPreviewKeyEvent { event ->
        when {
            event.key == Key.F && event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed -> {
                if (event.type == KeyEventType.KeyDown && !searchOpen) {
                    searchFromEditor = editorFocused
                    searchOpen = true
                }
                true
            }
            event.key == Key.Escape && (searchOpen || chatVisible) -> {
                if (event.type == KeyEventType.KeyDown) {
                    if (searchOpen && !searchFromEditor) closeSearch() else editMessage()
                }
                true
            }
            else -> false
        }
    }) {
        val wide = maxWidth >= if (LocalDensity.current.fontScale > 1.65f) 960.dp else 752.dp
        val short = maxHeight < 650.dp
        val editorHeight = ((if (short) 108.dp else 144.dp) + 44.dp * (LocalDensity.current.fontScale - 1).coerceIn(0f, 1.5f))
        val largeHeader = LocalDensity.current.fontScale > 1.35f && maxWidth < 780.dp
        val narrowHeader = largeHeader && maxWidth < 570.dp
        val conversationWidth = ((maxWidth - 16.dp) * 0.43f).coerceIn(312.dp, 520.dp)
        LaunchedEffect(wide, searchOpen) {
            if (wide) chatVisible = false
            else if (searchOpen) chatVisible = true
        }
        val composer: @Composable () -> Unit = {
            FlashCard(highlighted = acceptingFileDrag) {
                // In compact mode the editor is detached while reading. Request focus only
                // after this exact editor has been composed again, including after Reply.
                LaunchedEffect(editorFocusRequest, canEdit) {
                    if (editorFocusRequest > 0) {
                        if (canEdit) {
                            draftValue = draftValue.copy(selection = retainedSelection)
                            // Paste can be the first action. Compose uses the last measured
                            // paragraph for the IME caret, so let the new text lay out first.
                            withFrameNanos { }
                            editorFocus.requestFocus()
                        }
                        editorFocusRequest = 0
                    }
                }
                Surface(color = qetaraMist, contentColor = qetaraInk, shape = RoundedCornerShape(10.dp)) {
                    if (canEdit && peers.isEmpty() && state.receiverSelection == null) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            TextButton(::findReceiver, enabled = !state.busy, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                                Text(flashCopy("Buscar equipos", "Find devices"))
                            }
                            Box(Modifier.height(24.dp).width(1.dp).background(qetaraLine))
                            TextButton({
                                receiverForm = receiverForm.copy(manual = true)
                                selectingReceiver = true
                            }, enabled = !state.busy, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) {
                                Text(flashCopy("Buscar por IP", "Search by IP"))
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            WorkspaceIcon(WorkspaceGlyph.DEVICES, color = qetaraTeal)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val receiver = selected ?: state.receiverSelection
                                Text(receiver?.let { flashCopy("Para ${it.displayName()}", "To ${it.displayName()}") }
                                    ?: flashCopy("Elige un equipo receptor", "Choose a receiver"),
                                    style = MaterialTheme.typography.subtitle2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(when {
                                    selected != null -> selected.endpoint() + if (recent.any {
                                        it.phase == DesktopFlashPhase.COMPLETE && it.peer?.sameFlashEndpoint(selected) == true
                                    }) flashCopy(" · Verifica cada envío", " · Verify each transfer")
                                    else flashCopy(" · Por verificar", " · Not verified yet")
                                    receiver != null -> receiver.endpoint() + flashCopy(" · No disponible", " · Unavailable")
                                    else -> flashCopy("En la misma red local", "On the same local network")
                                }, style = MaterialTheme.typography.caption, color = qetaraMuted)
                            }
                            TextButton(::findReceiver, enabled = canEdit && !state.busy, modifier = Modifier.heightIn(min = 40.dp)) {
                                Text(if (selected == null) flashCopy("Elegir", "Choose") else flashCopy("Cambiar", "Change"))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = draftValue,
                    onValueChange = { value ->
                        val textChanged = value.text != draftValue.text
                        if (textChanged) controller.updateTextDraft(value.text)
                        if (controller.state.textDraft == value.text) {
                            if (textChanged || !value.selection.collapsed) retainedSelection = value.selection
                            draftValue = value
                        }
                    },
                    label = { Text(flashCopy("Mensaje", "Message")) },
                    placeholder = { Text(if (state.session.active) flashCopy("Escribe o pega un mensaje…", "Write or paste a message…")
                        else flashCopy("Activa Flash para escribir o pegar texto", "Turn on Flash to write or paste text")) },
                    enabled = canEdit, maxLines = if (short) 4 else 6,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = editorHeight)
                        .focusRequester(editorFocus)
                        .onFocusChanged {
                            editorFocused = it.isFocused
                            if (!it.isFocused) {
                                enterHeld = false
                                shortcutArmed = null
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.key != Key.Enter) false
                            else if (event.type == KeyEventType.KeyDown) {
                                val shortcut = event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed && !event.isShiftPressed
                                if (!enterHeld) {
                                    enterHeld = true
                                    shortcutArmed = if (shortcut && canSendText) selected to state.draftRevision else null
                                }
                                shortcut
                            } else if (event.type == KeyEventType.KeyUp) {
                                // Send on release: OS key repeats cannot submit another text.
                                val armed = shortcutArmed
                                val send = armed != null && canSendText && selected?.sameFlashEndpoint(armed.first) == true &&
                                    armed.second == controller.state.draftRevision
                                val consumed = armed != null || event.isCtrlPressed
                                enterHeld = false
                                shortcutArmed = null
                                if (send) controller.sendText()
                                consumed
                            } else false
                        }
                )
                if (hasFiles) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${flashFileCount(state.selectedFiles.size)} · $totalLabel",
                                Modifier.weight(1f), style = MaterialTheme.typography.subtitle2)
                            TextButton({ reviewingFiles = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text(flashCopy("Revisar", "Review"))
                            }
                        }
                        state.selectedFiles.take(if (short) 1 else 2).forEach { file ->
                            FlashAttachmentRow(file, inspection.detailFor(file), state.canAttachFiles) { controller.removeFile(file) }
                        }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val textScale = LocalDensity.current.fontScale
                    val wrapActions = when (sendActions) {
                        DesktopFlashSendActions.BOTH -> maxWidth < (560 * textScale).dp
                        DesktopFlashSendActions.FILES, DesktopFlashSendActions.MESSAGE -> maxWidth < (320 * textScale).dp
                        else -> false
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onChooseFile, enabled = state.canAttachFiles, shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                                Text(flashCopy("Adjuntar", "Attach"))
                            }
                            TextButton({
                                val cursor = controller.pasteText(retainedSelection.start, retainedSelection.end)
                                cursor?.let { position ->
                                    draftValue = TextFieldValue(controller.state.textDraft, TextRange(position))
                                    retainedSelection = draftValue.selection
                                    editorFocusRequest++
                                }
                            }, enabled = canEdit, modifier = Modifier.heightIn(min = 44.dp)) { Text(flashCopy("Pegar", "Paste")) }
                            Spacer(Modifier.weight(1f))
                            if (!wrapActions) FlashSendButtons(sendActions, state.selectedFiles.size, canSendText, canSendFiles,
                                controller::sendText, controller::send)
                        }
                        if (wrapActions) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FlashSendButtons(sendActions, state.selectedFiles.size, canSendText, canSendFiles,
                                controller::sendText, controller::send)
                        }
                    }
                }
                // Keep one live announcement per action. During a transfer the status
                // panel is hidden, so leave editing errors visible next to the draft.
                val showStatus = transfer == null && !state.sendPending
                val inlineError = !showStatus && state.error
                Text(when {
                    inlineError -> state.status
                    acceptingFileDrag -> flashCopy("Suelta para adjuntar. Después podrás enviar.", "Drop to attach. You can send afterwards.")
                    state.busy -> flashCopy("Puedes preparar otro mensaje mientras termina la transferencia.", "You can draft another message during the transfer.")
                    draftBytes >= FLASH_TEXT_MAX_BYTES * 3 / 4 -> "$draftBytes / $FLASH_TEXT_MAX_BYTES bytes"
                    hasText -> flashCopy("Ctrl + Enter envía el mensaje · Enter añade una línea", "Ctrl + Enter sends the message · Enter adds a line")
                    else -> flashCopy("Adjunta archivos o arrástralos a esta ventana.", "Attach files or drop them into this window.")
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.caption, color = when {
                        inlineError -> MaterialTheme.colors.error
                        acceptingFileDrag -> qetaraTeal
                        else -> qetaraMuted
                    })
                if (showStatus) {
                    Divider(color = qetaraLine)
                    Box(Modifier.fillMaxWidth().heightIn(min = if (short) 40.dp else 78.dp), contentAlignment = Alignment.CenterStart) {
                        when {
                            tooManyFiles || unavailable != null -> Text(if (tooManyFiles)
                                flashCopy("Puedes enviar hasta $FLASH_MAX_BATCH_FILES archivos por lote.", "Send up to $FLASH_MAX_BATCH_FILES files per batch.")
                                else flashCopy("Quita «${unavailable?.name}» o vuelve a adjuntarlo. No se puede leer.", "Remove “${unavailable?.name}” or attach it again. It can’t be read."),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.body2, color = MaterialTheme.colors.error)
                            else -> Text(when {
                                state.error -> state.status
                                state.receiverSelection != null && selected == null -> nextStep
                                else -> statusFeedback?.resolve() ?: nextStep
                            }, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.body2, color = if (state.error) MaterialTheme.colors.error else qetaraMuted)
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!narrowHeader) WorkspaceIcon(WorkspaceGlyph.FLASH, color = qetaraTeal)
                Column(Modifier.weight(1f)) {
                    Text("Flash", style = if (narrowHeader) MaterialTheme.typography.subtitle1 else MaterialTheme.typography.h6, fontWeight = FontWeight.SemiBold)
                    Text(when {
                        state.starting -> flashCopy("Activando…", "Starting…")
                        state.session.active && narrowHeader -> remaining
                        state.session.active -> flashCopy("Activo · $remaining", "Active · $remaining")
                        narrowHeader -> "30 min"
                        else -> flashCopy("Desactivado", "Off") },
                        style = MaterialTheme.typography.caption, color = if (state.session.active) qetaraTeal else qetaraMuted)
                }
                if (largeHeader) {
                    IconButton({ sessionDetails = true }, Modifier.semantics { contentDescription = flashCopy("Detalles de Flash", "Flash details") }) {
                        WorkspaceIcon(WorkspaceGlyph.INFO, Modifier.size(24.dp), color = qetaraTeal)
                    }
                } else TextButton({ sessionDetails = true }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(flashCopy("Detalles", "Details")) }
                if (state.session.active || state.starting) {
                    OutlinedButton({ if (state.busy) confirmStop = true else controller.stop() }, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 40.dp)) {
                        Text(flashCopy("Desactivar", "Turn off"))
                    }
                } else {
                    Button({ controller.start(deviceName) }, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp),
                        elevation = ButtonDefaults.elevation(0.dp)) { Text(if (narrowHeader) flashCopy("Activar", "Turn on") else flashCopy("Activar · 30 min", "Turn on · 30 min")) }
                }
                TextButton(onBack, contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.semantics { contentDescription = flashCopy("Volver a Qetara", "Back to Qetara") }) {
                    Text(flashCopy("Volver", "Back"))
                }
            }
            // Keep cancellation reachable even in the minimum window or while reading the thread.
            if (transfer != null) FlashActiveTransfer(transfer) { controller.cancel(transfer.id) }
            else if (state.sendPending) LinearProgressIndicator(Modifier.fillMaxWidth(), color = qetaraTeal, backgroundColor = qetaraLine)
            if (!wide && (state.session.active || recent.isNotEmpty() || chatVisible)) {
                val scope = state.receiverSelection?.takeUnless { reading.allDevices }
                val preview = remember(recent, scope) { flashChatPreview(recent, scope) }
                val detail = preview.detail?.takeUnless { chatVisible || state.busy }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton({
                        if (chatVisible) editMessage() else chatVisible = true
                    }, modifier = if (detail == null) Modifier.fillMaxWidth() else Modifier.heightIn(min = 44.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp)) {
                        WorkspaceIcon(WorkspaceGlyph.CHAT, Modifier.size(18.dp), qetaraTeal)
                        Spacer(Modifier.width(8.dp))
                        if (chatVisible) {
                            Text(flashCopy("Volver al mensaje", "Back to message"))
                        } else {
                            Text("Chat (${preview.count})")
                            if (detail == null) {
                                Spacer(Modifier.width(10.dp))
                                Text(when {
                                    preview.otherCount > 0 -> flashCopy("+${preview.otherCount} en otros chats", "+${preview.otherCount} in other chats")
                                    preview.latest != null -> preview.latest.peerLabel + " · " + (preview.latest.textBody ?: preview.latest.displayName)
                                    else -> flashCopy("Abrir conversación", "Open conversation")
                                }, Modifier.weight(1f), style = MaterialTheme.typography.caption, color = qetaraMuted,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    // A short editor can push the full result below the fold. Never preview an
                    // unconfirmed send like a normal message, or turn this shortcut into a retry.
                    if (detail != null) {
                        val color = if (detail.phase.needsAttention) MaterialTheme.colors.error else qetaraTeal
                        OutlinedButton({ openedEntryId = detail.id }, modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)) {
                            WorkspaceIcon(WorkspaceGlyph.INFO, Modifier.size(18.dp), color)
                            Spacer(Modifier.width(6.dp))
                            Text(flashTransferStatus(detail), color = color, style = MaterialTheme.typography.caption,
                                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (welcome || wide || !chatVisible) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.fillMaxSize().verticalScroll(pageScroll).padding(end = 10.dp, bottom = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            if (welcome) {
                                Box(Modifier.widthIn(max = 680.dp)) {
                                    FlashWelcome(state.visibleName(deviceName), state.directory, state.status.takeIf { state.error },
                                        acceptingFileDrag, onChooseFile) { sessionDetails = true }
                                }
                            } else composer()
                        }
                        if (pageScroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(pageScroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                    }
                }
                if (!welcome && (wide || chatVisible)) FlashConversationPane(
                    controller, reading, recent, peers, searchOpen, query, { query = it },
                    { if (searchOpen) closeSearch() else searchOpen = true }, ::chooseReceiver, ::findReceiver,
                    { openedEntryId = it.id }, if (wide) Modifier.width(conversationWidth).fillMaxHeight() else Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
    if (selectingReceiver && movingTo == null) FlashReceiverDialog(controller, peers, localAddresses, interfaceLabels,
        receiverForm, { receiverForm = it }, ::chooseReceiver) {
        selectingReceiver = false
        if (!chatVisible) editorFocusRequest++
    }
    movingTo?.let { (from, to) ->
        val available = peers.liveMatch(to, now)
        FlashChangeReceiverDialog(from, available ?: to, available != null && state.session.active && !state.busy, onCancel = { movingTo = null }) {
            if (controller.choosePeer(to, from)) {
                movingTo = null
                selectingReceiver = false
                editMessage()
            }
        }
    }
    if (sessionDetails) FlashSessionDialog(state, deviceName, localAddresses, onChooseDirectory, { sessionDetails = false }, interfaceLabels)
    if (reviewingFiles) FlashModal(flashCopy("Archivos adjuntos", "Attachments"), { reviewingFiles = false }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${flashFileCount(state.selectedFiles.size)} · $totalLabel", Modifier.weight(1f))
            TextButton(controller::clearFiles, enabled = !state.busy) { Text(flashCopy("Quitar todos", "Remove all")) }
        }
        state.selectedFiles.forEach { file -> FlashAttachmentRow(file, inspection.detailFor(file), state.canAttachFiles) { controller.removeFile(file) } }
        if (state.selectedFiles.isEmpty()) Text(flashCopy("No hay archivos adjuntos.", "No attachments."), color = qetaraMuted)
    }
    state.transfers.firstOrNull { it.id == openedEntryId }?.let { entry ->
        FlashEntryDialog(entry, controller) { openedEntryId = null }
    }
    if (confirmStop) DesktopActionDialog(
        title = flashCopy("¿Desactivar Flash?", "Turn off Flash?"),
        onDismissRequest = { confirmStop = false },
        text = { Text(flashCopy("Se detendrán la transferencia y las solicitudes pendientes de Flash. Los archivos ya guardados se conservan.", "The current transfer and pending Flash requests will stop. Files already saved are kept.")) },
        dismissButton = {
            TextButton({ confirmStop = false }, modifier = Modifier.heightIn(min = 44.dp)) { Text(flashCopy("Seguir en Flash", "Keep Flash on")) }
        },
        confirmButton = {
            OutlinedButton({ confirmStop = false; controller.stop() }, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                Text(flashCopy("Desactivar Flash", "Turn off Flash"))
            }
        }
    )
}

@Composable
private fun FlashAttachmentRow(file: File, info: DesktopSelectedFileInfo?, enabled: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        WorkspaceIcon(WorkspaceGlyph.FILE, Modifier.size(18.dp), color = qetaraMuted)
        Text(file.name, Modifier.weight(1f), style = MaterialTheme.typography.body2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(when {
            info == null -> "…"
            info.problem != null -> flashCopy("No disponible", "Unavailable")
            else -> formatBytes(info.bytes ?: 0L)
        }, style = MaterialTheme.typography.caption, color = if (info?.problem != null) MaterialTheme.colors.error else qetaraMuted)
        TextButton(onRemove, enabled = enabled, contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.heightIn(min = 40.dp).semantics { contentDescription = flashCopy("Quitar ${file.name}", "Remove ${file.name}") }) {
            Text(flashCopy("Quitar", "Remove"))
        }
    }
}

@Composable
private fun FlashSendButtons(
    actions: DesktopFlashSendActions, fileCount: Int, canSendText: Boolean, canSendFiles: Boolean,
    onSendText: () -> Unit, onSendFiles: () -> Unit
) {
    if (actions == DesktopFlashSendActions.BOTH) {
        OutlinedButton(onSendText, enabled = canSendText, shape = RoundedCornerShape(8.dp),
            modifier = Modifier.heightIn(min = 44.dp)) { Text(flashCopy("Enviar mensaje", "Send message")) }
    } else if (actions == DesktopFlashSendActions.MESSAGE) {
        Button(onSendText, enabled = canSendText, shape = RoundedCornerShape(8.dp),
            modifier = Modifier.heightIn(min = 44.dp), elevation = ButtonDefaults.elevation(0.dp)) {
            Text(flashCopy("Enviar mensaje", "Send message"))
        }
    }
    if (actions == DesktopFlashSendActions.FILES || actions == DesktopFlashSendActions.BOTH) {
        Button(onSendFiles, enabled = canSendFiles, shape = RoundedCornerShape(8.dp),
            modifier = Modifier.heightIn(min = 44.dp), elevation = ButtonDefaults.elevation(0.dp)) {
            Text(if (fileCount == 1) flashCopy("Enviar 1 archivo", "Send 1 file") else flashCopy("Enviar $fileCount archivos", "Send $fileCount files"))
        }
    }
}

@Composable
private fun FlashWelcome(
    deviceName: String, selectedDirectory: File, error: String?, highlighted: Boolean,
    onChooseFile: () -> Unit, onDetails: () -> Unit
) {
    FlashCard(highlighted) {
        Surface(color = qetaraMist, contentColor = qetaraInk, shape = RoundedCornerShape(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WorkspaceIcon(WorkspaceGlyph.DEVICES, color = qetaraTeal)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(flashCopy("Nombre al activar Flash", "Visible name when Flash is on"), style = MaterialTheme.typography.caption, color = qetaraMuted)
                    Text(deviceName, style = MaterialTheme.typography.subtitle1)
                }
            }
        }
        if (error != null) Text(error, style = MaterialTheme.typography.body2, color = MaterialTheme.colors.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Spacer(Modifier.height(2.dp))
        Text(flashCopy("Comparte sin crear una sesión", "Share without setting up a session"),
            style = MaterialTheme.typography.h6, modifier = Modifier.semantics { heading() })
        Text(flashCopy("Activa Flash en ambos equipos en la misma red de confianza. Elige el destinatario y compara el código en ambas pantallas antes de aceptar.",
            "Turn on Flash on both devices on the same trusted network. Choose the recipient and compare the code on both screens before accepting."))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onChooseFile, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                Text(flashCopy("Preparar archivos", "Prepare files"))
            }
            Text(if (highlighted) flashCopy("Suelta aquí para adjuntar.", "Drop here to attach.")
                else flashCopy("También puedes arrastrarlos aquí.", "You can also drag them here."),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        Divider(Modifier.padding(vertical = 4.dp), color = qetaraLine)
        Text(flashCopy("El chat es temporal. Los archivos y los textos recibidos como .txt se guardan en esta carpeta.",
            "The chat is temporary. Received files and messages saved as .txt stay in this folder."),
            style = MaterialTheme.typography.body2, color = qetaraMuted)
        Text(selectedDirectory.absolutePath, style = MaterialTheme.typography.caption, color = qetaraMuted)
        TextButton(onDetails, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(flashCopy("Revisar carpeta de recepción", "Review save folder"))
        }
    }
}

@Composable
private fun FlashCard(highlighted: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Surface(color = qetaraCanvasElevated, contentColor = qetaraInk, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (highlighted) 2.dp else 1.dp, if (highlighted) qetaraTeal else qetaraLine)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun FlashActiveTransfer(entry: DesktopFlashTransfer, onCancel: () -> Unit) {
    Surface(color = qetaraMist, contentColor = qetaraInk, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, qetaraLine)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(when {
                        !entry.isMessage -> entry.displayName
                        entry.outgoing -> flashCopy("Enviando texto", "Sending message")
                        else -> flashCopy("Recibiendo texto", "Receiving message")
                    },
                        style = MaterialTheme.typography.subtitle2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((if (entry.outgoing) flashCopy("Para ", "To ") else flashCopy("De ", "From ")) + entry.peerLabel + " · " + entry.detail,
                        style = MaterialTheme.typography.caption, color = qetaraMuted, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                OutlinedButton(onCancel, enabled = !entry.cancelling, shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 40.dp)) {
                    Text(if (entry.cancelling) flashCopy("Cancelando…", "Cancelling…") else flashCopy("Cancelar", "Cancel"))
                }
            }
            if (entry.phase == DesktopFlashPhase.TRANSFERRING) {
                val progress = if (entry.totalBytes > 0) (entry.transferredBytes.toDouble() / entry.totalBytes).coerceIn(0.0, 1.0).toFloat() else 0f
                LinearProgressIndicator(progress, Modifier.fillMaxWidth(), color = qetaraTeal, backgroundColor = qetaraLine)
                Text(flashCopy("${formatBytes(entry.transferredBytes)} de ${formatBytes(entry.totalBytes)}", "${formatBytes(entry.transferredBytes)} of ${formatBytes(entry.totalBytes)}"), style = MaterialTheme.typography.caption, color = qetaraMuted)
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = qetaraTeal, backgroundColor = qetaraLine)
            }
        }
    }
}

private fun flashEntryTitle(entry: DesktopFlashTransfer): String = if (entry.textBody != null) {
    if (!entry.outgoing) flashCopy("Texto recibido", "Received message") else if (entry.phase == DesktopFlashPhase.COMPLETE) flashCopy("Texto enviado", "Sent message") else flashCopy("Texto para enviar", "Message to send")
} else entry.displayName

@Composable
private fun FlashChangeReceiverDialog(from: FlashPeer, to: FlashPeer, available: Boolean, onCancel: () -> Unit, onMove: () -> Unit) {
    val newSession = from.address == to.address && from.port == to.port && from.id != to.id
    DesktopActionDialog(
        onDismissRequest = onCancel,
        title = if (newSession) flashCopy("Nueva sesión de Flash", "New Flash session")
            else flashCopy("¿Cambiar el destinatario?", "Change receiver?"),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (newSession) {
                    Text(flashCopy("Cambió la sesión de Flash. Comprueba que este sea el equipo correcto.",
                        "The Flash session changed. Check that this is the right device."))
                } else {
                    Text(flashCopy("Preparado para ${from.displayName()} · ${from.endpoint()}",
                        "Prepared for ${from.displayName()} · ${from.endpoint()}"))
                }
                Text(flashCopy("Para ${to.displayName()} · ${to.endpoint()}", "To ${to.displayName()} · ${to.endpoint()}"),
                    style = MaterialTheme.typography.subtitle1, color = qetaraTeal)
                Text(if (available) flashCopy("El borrador y los adjuntos quedarán listos sin enviarse.", "Your draft and attachments will be ready. Nothing will be sent yet.")
                    else flashCopy("El equipo ya no está disponible. Vuelve a buscarlo.", "Device unavailable. Search for it again."),
                    style = MaterialTheme.typography.body2, color = if (available) qetaraMuted else MaterialTheme.colors.error)
            }
        },
        dismissButton = { TextButton(onCancel) { Text(flashCopy("Cancelar", "Cancel")) } },
        confirmButton = {
            Button(onMove, enabled = available, shape = RoundedCornerShape(8.dp)) {
                Text(if (newSession) flashCopy("Usar nueva sesión", "Use new session")
                    else flashCopy("Cambiar equipo", "Change device"))
            }
        }
    )
}

@Composable
private fun FlashModal(
    title: String, onDismiss: () -> Unit, secondaryAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    DesktopActionDialog(
        title = title, onDismissRequest = onDismiss,
        dismissButton = secondaryAction,
        confirmButton = { TextButton(onDismiss, modifier = Modifier.heightIn(min = 44.dp)) { Text(flashCopy("Cerrar", "Close")) } }
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

// Keep a partial address through Escape and the draft confirmation, scoped to this activation.
private data class FlashReceiverForm(val manual: Boolean = false, val address: String = "", val port: String = "8989")

@Composable
private fun FlashReceiverDialog(controller: DesktopFlashController, peers: List<FlashPeer>, localAddresses: List<String>,
    interfaceLabels: Map<String, String>, form: FlashReceiverForm, onChange: (FlashReceiverForm) -> Unit,
    onChoose: (FlashPeer) -> Unit, onDismiss: () -> Unit) {
    val state = controller.state
    val (manual, address, port) = form
    val target = desktopFlashManualTarget(address, port, localAddresses)
    val canonical = desktopFlashAddress(address)
    val self = canonical != null && (canonical.startsWith("127.") || localAddresses.any { canonical == desktopFlashAddress(it) })
    val search = state.session.search
    val checkingAddress = search?.checkingAddress == true
    val title = if (manual) flashCopy("Buscar por IP", "Search by IP")
        else flashCopy("Elegir equipo receptor", "Choose a receiver")
    FlashModal(title, onDismiss, secondaryAction = {
        TextButton({ onChange(form.copy(manual = !manual)) }, enabled = !state.busy, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(if (manual) flashCopy("Ver equipos", "View devices") else flashCopy("Buscar por IP", "Search by IP"))
        }
    }) {
        if (!manual) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(flashCopy("Activa Flash en el otro equipo y conéctalo a la misma red local.", "Turn on Flash on the other device and connect it to the same local network."), Modifier.weight(1f), style = MaterialTheme.typography.body2, color = qetaraMuted)
                OutlinedButton(controller::discover, enabled = state.session.active && !checkingAddress && !state.busy,
                    shape = RoundedCornerShape(8.dp)) { Text(flashCopy("Buscar", "Search")) }
            }
            if (search != null && search.address == null) {
                val feedback = when (search.phase) {
                    FlashSearchPhase.SEARCHING -> flashCopy("Buscando equipos con Flash…", "Looking for devices with Flash…")
                    FlashSearchPhase.NO_REPLY -> flashCopy("Sin respuesta. Si buscas un móvil, enciende su pantalla y abre Flash.",
                        "No reply. If you’re looking for a phone, wake its screen and open Flash.")
                    FlashSearchPhase.FAILED -> flashFailureText(search.failureCode ?: "discovery_failed").resolve()
                    FlashSearchPhase.FOUND -> null
                }
                if (feedback != null) Text(feedback, style = MaterialTheme.typography.body2,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (peers.isEmpty()) {
                Surface(color = qetaraCanvas, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, qetaraLine)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(flashCopy("No hay equipos disponibles", "No devices available"), style = MaterialTheme.typography.subtitle2)
                        if (search?.phase != FlashSearchPhase.FAILED || search.address != null) {
                            Text(flashCopy("Una VPN en cualquiera de los equipos puede limitar la conexión. Prueba a buscar por IP.",
                                "A VPN on either device may limit the connection. Try searching by IP."), style = MaterialTheme.typography.body2, color = qetaraMuted)
                        }
                        FlashReceiveHelp(localAddresses, interfaceLabels)
                    }
                }
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                peers.forEach { peer ->
                    val selected = peer == state.selectedPeer
                    val rechecking = checkingAddress && search?.address == peer.address && search.port == peer.port
                    Surface(
                        modifier = Modifier.fillMaxWidth().selectable(selected = selected, enabled = state.session.active && !state.busy && !rechecking, role = Role.RadioButton,
                            onClick = { onChoose(peer) }),
                        color = if (selected) qetaraMist else qetaraCanvasElevated, shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) qetaraTeal else qetaraLine)
                    ) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected, onClick = null)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(peer.label.ifBlank { flashCopy("Equipo Flash", "Flash device") }, style = MaterialTheme.typography.subtitle2)
                                Text("${peer.address}:${peer.port}", style = MaterialTheme.typography.caption, color = qetaraMuted)
                                Text(flashCopy("Identidad por verificar", "Identity not yet verified"), style = MaterialTheme.typography.caption, color = qetaraMuted)
                            }
                        }
                    }
                }
            }
            Text(flashCopy("Elegir un equipo no verifica su identidad. Compararás el código antes de cada envío.", "Choosing a device does not verify its identity. Compare the code before each transfer."), style = MaterialTheme.typography.caption, color = qetaraMuted)
            if (state.error) Text(state.status, color = MaterialTheme.colors.error, style = MaterialTheme.typography.body2,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else {
            val focus = remember { FocusRequester() }
            val canSearch = state.session.active && target != null && !state.busy && !checkingAddress
            fun lookup() {
                if (canSearch) controller.discoverAt(target.address, target.port.toString())
            }
            // A key released after moving here from the editor must never trigger a lookup.
            var armedEnter by remember(target, canSearch) { mutableStateOf<Key?>(null) }
            val fieldFocus = Modifier.onFocusChanged { if (!it.isFocused) armedEnter = null }
            val fieldColors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = qetaraInk, unfocusedLabelColor = qetaraMuted, placeholderColor = qetaraMuted
            )
            val portWidth = (112 + 32 * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)).dp
            Row(Modifier.onPreviewKeyEvent { event ->
                if (event.key != Key.Enter && event.key != Key.NumPadEnter) false
                else {
                    val plain = !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed && !event.isShiftPressed
                    if (event.type == KeyEventType.KeyDown) {
                        armedEnter = event.key.takeIf { plain && canSearch }
                    } else if (event.type == KeyEventType.KeyUp) {
                        val submit = plain && armedEnter == event.key
                        armedEnter = null
                        if (submit) lookup()
                    }
                    true
                }
            }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(address, { onChange(form.copy(address = it)) },
                    label = { Text(flashCopy("IP del otro equipo", "Other device’s IP")) }, placeholder = { Text("192.168.1.25") },
                    colors = fieldColors, enabled = state.session.active && !checkingAddress, singleLine = true,
                    modifier = fieldFocus.weight(1f).focusRequester(focus), shape = RoundedCornerShape(8.dp))
                OutlinedTextField(port, { onChange(form.copy(port = it)) }, label = { Text(flashCopy("Puerto", "Port")) },
                    colors = fieldColors, enabled = state.session.active && !checkingAddress, singleLine = true,
                    modifier = fieldFocus.width(portWidth), shape = RoundedCornerShape(8.dp))
            }
            LaunchedEffect(Unit) {
                if (!checkingAddress) focus.requestFocus()
            }
            if (target == null && (address.isNotBlank() || port.isBlank())) {
                Text(when {
                    self -> flashCopy("Esa es la dirección de este equipo. Usa la del otro.", "That is this device’s address. Use the other one.")
                    canonical == null -> flashCopy("Usa una IPv4 local completa, sin el puerto.", "Enter a full local IPv4 address without the port.")
                    else -> flashCopy("Escribe un puerto entre 1 y 65535.", "Enter a port from 1 to 65535.")
                }, color = MaterialTheme.colors.error, style = MaterialTheme.typography.body2)
            }
            val found = search?.result(peers)?.takeIf { it.address == target?.address && it.port == target.port }
            if (found != null) {
                Button({ onChoose(found) }, enabled = !state.busy,
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(flashCopy("Elegir ${found.displayName()} · ${found.endpoint()}", "Choose ${found.displayName()} · ${found.endpoint()}"))
                }
            }
            if (search?.phase == FlashSearchPhase.FAILED && target != null &&
                search.address == target.address && search.port == target.port) {
                Text(search.failureCode?.takeUnless { it == "discovery_failed" }?.let { flashFailureText(it).resolve() } ?: flashCopy(
                    "Sin respuesta. Comprueba la IP y abre Flash en ambos equipos con las pantallas encendidas. Si usas una VPN, revisa el acceso a la red local.",
                    "No reply. Check the IP and open Flash on both devices with their screens on. If you use a VPN, check its local network access."),
                    color = MaterialTheme.colors.error, style = MaterialTheme.typography.body2,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            OutlinedButton({ lookup() }, enabled = canSearch,
                shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                Text(if (checkingAddress) flashCopy("Comprobando la dirección…", "Checking the address…")
                    else flashCopy("Buscar esta dirección", "Search this address"),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (search?.suggestReverseLookup == true && target != null &&
                search.address == target.address && search.port == target.port) {
                key(search) { FlashReceiveHelp(localAddresses, interfaceLabels) }
            }
            Text(flashCopy("La IP y el puerto están en Detalles de sesión del otro equipo. La búsqueda no envía texto ni archivos.", "Find the IP and port in the other device’s session details. Searching does not send text or files."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        }
    }
}

@Composable
private fun FlashReceiveHelp(localAddresses: List<String>, labels: Map<String, String>) {
    val candidates = desktopFlashReceiveAddresses(localAddresses, labels)
    if (candidates.isEmpty()) return
    var showing by remember(candidates) { mutableStateOf(false) }
    TextButton({ showing = !showing }, modifier = Modifier.heightIn(min = 44.dp)) {
        Text(if (showing) flashCopy("Ocultar mi IP", "Hide my IP")
            else flashCopy("Mostrar mi IP para recibir", "Show my IP to receive"))
    }
    if (showing) {
        Text(flashCopy("En el otro equipo, abre Flash y busca esta IP. Puede que solo puedas recibir desde allí.",
            "Open Flash on the other device and search for this IP. You may only be able to receive from that device."),
            style = MaterialTheme.typography.body2, color = qetaraMuted)
        candidates.forEach { address ->
            DesktopAddressRow(labels[address], address, FLASH_PORT.toString())
        }
    }
}

@Composable
internal fun FlashSessionDialog(state: DesktopFlashUiState, deviceName: String, localAddresses: List<String>, onChooseDirectory: () -> Unit,
    onDismiss: () -> Unit, interfaceLabels: Map<String, String> = emptyMap()) {
    FlashModal(flashCopy("Detalles de sesión", "Session details"), onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(state.visibleName(deviceName), style = MaterialTheme.typography.subtitle1)
            Text(flashCopy("Conexión temporal para enviar y recibir en la misma red local.", "A temporary connection to send and receive on the same local network."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        }
        Divider(color = qetaraLine)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(flashCopy("Guardar lo recibido en", "Save received items in"), Modifier.weight(1f), style = MaterialTheme.typography.subtitle2)
                TextButton(onChooseDirectory, enabled = !state.session.active && !state.starting) { Text(flashCopy("Cambiar", "Change")) }
            }
            SelectionContainer { Text(state.directory.absolutePath, style = MaterialTheme.typography.body2) }
            Text(if (state.session.active) flashCopy("La carpeta queda fija mientras Flash esté activo.", "The folder cannot change while Flash is active.") else flashCopy("Puedes cambiar la carpeta antes de activar Flash.", "You can change the folder before turning on Flash."), style = MaterialTheme.typography.caption, color = qetaraMuted)
            Text(flashCopy("El texto recibido también se guarda como .txt en esta carpeta.", "Received text is also saved as .txt in this folder."), style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        Divider(color = qetaraLine)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(flashCopy("Dirección de este equipo", "This device’s address"), style = MaterialTheme.typography.subtitle2)
            when {
                !state.session.active -> Text(flashCopy("Activa Flash para consultar la dirección de esta sesión.", "Turn on Flash to see this session’s address."), style = MaterialTheme.typography.body2, color = qetaraMuted)
                localAddresses.isEmpty() -> Text(flashCopy("No hay una dirección local disponible. Comprueba tu conexión Wi-Fi o Ethernet.", "No local address available. Check your Wi-Fi or Ethernet connection."), style = MaterialTheme.typography.body2, color = qetaraMuted)
                else -> {
                    localAddresses.distinct().forEach { address ->
                        DesktopAddressRow(interfaceLabels[address], address, state.session.port.toString())
                    }
                    Text(flashCopy("La otra persona puede usarla en Buscar por IP.", "The other person can use it in Search by IP."), style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
            }
        }
        Divider(color = qetaraLine)
        Text(flashCopy("Cada envío se confirma en ambos equipos. Un lote se aprueba completo; los próximos envíos requieren otra confirmación.", "Both devices confirm each transfer. Approval covers the entire batch; later transfers require a new confirmation."), style = MaterialTheme.typography.body2, color = qetaraMuted)
    }
}

@Composable
private fun FlashEntryDialog(entry: DesktopFlashTransfer, controller: DesktopFlashController, onDismiss: () -> Unit) {
    var copyFeedback by remember(entry.id) { mutableStateOf<Pair<DesktopText, Boolean>?>(null) }
    FlashModal(if (entry.textBody != null) flashEntryTitle(entry) else flashCopy("Detalle de transferencia", "Transfer details"), onDismiss) {
        if (entry.textBody == null) SelectionContainer { Text(entry.displayName, style = MaterialTheme.typography.subtitle1) }
        Text((if (entry.outgoing) flashCopy("Para ", "To ") else flashCopy("De ", "From ")) + entry.peerLabel + " · " + formatBytes(entry.totalBytes), style = MaterialTheme.typography.body2, color = qetaraMuted)
        entry.peer?.let { SelectionContainer { Text(it.endpoint(), style = MaterialTheme.typography.body2, color = qetaraMuted) } }
        Text(entry.detail, style = MaterialTheme.typography.body2, color = if (entry.phase.needsAttention) MaterialTheme.colors.error else qetaraMuted)
        entry.textBody?.let { body ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({
                    controller.copyText(entry.id)
                    copyFeedback = controller.state.statusText to controller.state.error
                }, shape = RoundedCornerShape(8.dp)) { Text(flashCopy("Copiar texto", "Copy text")) }
                copyFeedback?.let { (text, error) ->
                    Text(text.resolve(), style = MaterialTheme.typography.caption,
                        color = if (error) MaterialTheme.colors.error else qetaraMuted,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            Divider(color = qetaraLine)
            SelectionContainer { Text(body, style = MaterialTheme.typography.body1) }
        }
        if (entry.phase == DesktopFlashPhase.COMPLETE && entry.file != null && (entry.textBody == null || !entry.outgoing)) {
            TextButton({ controller.showFolder(entry.file) }) { Text(flashCopy("Ver en carpeta", "Show in folder")) }
        }
    }
}


/** Visible even while the main workspace is open; no identity decision is inferred from navigation. */
@Composable
internal fun DesktopFlashApprovalHost(controller: DesktopFlashController) {
    val state = controller.state
    val now = flashClock(state.session.active)
    val pending = state.session.approvals.filter { it.expiresAtMs > now }
    val approval = pending.firstOrNull() ?: return
    DesktopFlashApprovalDialog(approval, pending.size, now) { accepted -> controller.decide(approval, accepted) }
}

@Composable
internal fun DesktopFlashApprovalDialog(approval: FlashApproval, count: Int, now: Long, decide: (Boolean) -> Unit) {
    var compared by remember(approval) { mutableStateOf(false) }
    val scroll = key(approval.requestId) { rememberScrollState() }
    val fileCount = approval.files.size
    val isBatch = fileCount > 1
    val isText = approval.files.singleOrNull()?.let { isFlashMessageOffer(it.fileName, it.totalBytes, approval.files.size) } == true
    val remaining = ((approval.expiresAtMs - now).coerceAtLeast(0) + 999) / 1000
    val approveAction = when {
        isText && approval.outgoing -> flashCopy("Enviar texto", "Send message")
        isText -> flashCopy("Recibir texto", "Receive message")
        approval.outgoing -> flashCopy("Enviar ${flashFileCount(fileCount)}", "Send ${flashFileCount(fileCount)}")
        else -> flashCopy("Recibir ${flashFileCount(fileCount)}", "Receive ${flashFileCount(fileCount)}")
    }
    val title = if (approval.outgoing) flashCopy("Verifica antes de enviar", "Verify before sending")
        else flashCopy("Verifica antes de recibir", "Verify before receiving")
    DesktopReviewDialog(
        title = "$title · $remaining s",
        onDismiss = { decide(false) }, dismissOnClickOutside = false,
        actions = { compact ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)) {
                // The full code and both decisions stay visible even while reviewing the last file.
                Surface(color = qetaraMist, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, qetaraLine)) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 10.dp)) {
                        val codeSize = (maxWidth.value / (approval.verificationCode.length.coerceAtLeast(1) *
                            0.64f * LocalDensity.current.fontScale)).coerceIn(18f, 28f)
                        Text(approval.verificationCode, Modifier.fillMaxWidth().semantics {
                            contentDescription = flashCopy("Verificación: ", "Verification: ") + approval.verificationCode.toCharArray().joinToString(" ")
                        }, fontFamily = FontFamily.Monospace, fontSize = codeSize.sp, lineHeight = (codeSize * 1.3f).sp,
                            fontWeight = FontWeight.Bold, color = qetaraTeal, textAlign = TextAlign.Center)
                    }
                }
                Surface(color = if (compared) qetaraMist else qetaraCanvasElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, if (compared) qetaraTeal else qetaraLine)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).toggleable(compared, role = Role.Checkbox, onValueChange = { compared = it })
                            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(compared, onCheckedChange = null)
                        Text(if (compact) flashCopy("Comparé ambos códigos y coinciden.", "I checked both codes and they match.")
                            else flashCopy("Comparé el código en ambos equipos y coincide.", "I compared the full code on both devices and it matches."),
                            Modifier.weight(1f), style = MaterialTheme.typography.body2)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ decide(false) }, modifier = Modifier.heightIn(min = 44.dp)) { Text(flashCopy("Rechazar", "Reject")) }
                    Button(
                        { decide(true) }, enabled = compared && remaining > 0,
                        shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColors(backgroundColor = qetaraTeal, contentColor = Color.White), elevation = ButtonDefaults.elevation(0.dp)
                    ) {
                        Text(approveAction)
                    }
                }
            }
        }
    ) { compact ->
        Box(Modifier.fillMaxWidth().heightIn(max = 324.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(end = 14.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text((if (approval.outgoing) flashCopy("Enviar a ", "Send to ") else flashCopy("Recibir de ", "Receive from ")) + approval.peer.label,
                        fontWeight = FontWeight.SemiBold)
                    Text("${approval.peer.address}:${approval.peer.port}", style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
                Surface(color = qetaraCanvas, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, qetaraLine)) {
                    Column(Modifier.fillMaxWidth().padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text((if (isText) flashCopy("Texto", "Text") else flashFileCount(fileCount)) +
                            flashCopy(" · ${formatBytes(approval.totalBytes)} en total", " · ${formatBytes(approval.totalBytes)} total"),
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        if (!isText) SelectionContainer {
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                approval.files.forEach { file ->
                                    Text("${file.fileName} · ${formatBytes(file.totalBytes)}", style = MaterialTheme.typography.body2)
                                }
                            }
                        }
                    }
                }
                if (isBatch) {
                    Text(flashCopy("Se aprueban los $fileCount archivos de este lote. Los próximos envíos requieren otra confirmación.", "Approval covers all $fileCount files in this batch. Later transfers require a new confirmation."), style = MaterialTheme.typography.body2)
                    Text(flashCopy("Si no reconoces algún archivo o la verificación no coincide, rechaza la solicitud.", "If you do not recognize a file or the code does not match, reject the request."), style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
                if (count > 1) Text(flashCopy("Hay $count solicitudes pendientes.", "$count requests pending."),
                    style = MaterialTheme.typography.caption, color = qetaraMuted)
            }
            if (scroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}
