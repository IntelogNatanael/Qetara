package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifidrop.protocol.MAX_MESSAGE_CHARS
import java.io.File
import kotlinx.coroutines.delay

@Composable
internal fun DesktopChatTabs(
    scope: DesktopChatScope, unread: Map<String, Int>, joined: Boolean,
    onDirect: () -> Unit, onChannel: () -> Unit, onLeave: () -> Unit
) {
    val direct = unread.filterKeys { it.startsWith("DIRECT:") }.values.sum()
    val channel = unread[desktopConversationKey(DesktopChatScope.GLOBAL_LAN)] ?: 0
    fun count(n: Int) = if (n > 0) " ($n)" else ""
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth < (310 * LocalDensity.current.fontScale).dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (tab in DesktopChatScope.entries) {
                val selected = scope == tab
                val label = when {
                    tab == DesktopChatScope.DIRECT -> (if (compact) "Chat" else desktopCopy("Chat directo", "Direct chat")) + count(direct)
                    joined -> desktopCopy("Canal Wi-Fi", "Wi-Fi channel") + count(channel)
                    else -> desktopCopy("Unirme al canal", "Join channel") + count(channel)
                }
                TextButton(
                    onClick = if (tab == DesktopChatScope.DIRECT) onDirect else onChannel,
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 40.dp).semantics {
                        role = Role.Tab
                        this.selected = selected
                    },
                    colors = ButtonDefaults.textButtonColors(backgroundColor = if (selected) qetaraMist else qetaraCanvasElevated,
                        contentColor = if (selected) qetaraTeal else qetaraMuted)
                ) { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
            }
            Spacer(Modifier.weight(1f))
            if (joined) TextButton(onLeave, Modifier.semantics { contentDescription = desktopCopy("Salir del canal", "Leave channel") }) {
                Text(if (compact) desktopCopy("Salir", "Leave") else desktopCopy("Salir del canal", "Leave channel"))
            }
        }
    }
}

@Composable
internal fun DesktopChatScopeContent(
    scope: DesktopChatScope,
    lanPeers: List<DesktopLanPeer>,
    selectedDirectPeer: DesktopLanPeer?,
    onSelectDirectPeer: (DesktopLanPeer) -> Unit,
    globalLanJoined: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    attachmentPath: String,
    onChooseAttachment: () -> Unit,
    onClearAttachment: () -> Unit,
    messages: List<DesktopChatEntry>,
    status: String,
    messagePhase: DesktopTaskPhase,
    discoveryStatus: String,
    discoveryPhase: DesktopTaskPhase,
    onRefreshLan: () -> Unit,
    onSend: (DesktopChatScope) -> Unit,
    autoDownloadChannelFiles: Boolean,
    onAutoDownloadChannelFilesChange: (Boolean) -> Unit,
    onDownloadChannelFileOffer: (DesktopChatEntry) -> Unit,
    credentialsReady: Boolean = true,
    unreadCounts: Map<String, Int> = emptyMap(),
    messageBusy: Boolean = messagePhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING),
    onCancelSend: (() -> Unit)? = null,
    receiverActive: Boolean = false,
    onOpenReceive: (() -> Unit)? = null,
    channelRequestStatuses: Map<DesktopChannelOfferKey, DesktopChannelRequestStatus> = emptyMap(),
    rememberedPeers: List<DesktopLanPeer> = emptyList(),
    connectionIssue: String? = null
) {
    val direct = scope == DesktopChatScope.DIRECT
    val active = lanPeers.filter { it.sessionActive && it.ip.isNotBlank() && (direct || it.globalLanJoined) }.distinctBy { it.ip }
    val choices = if (direct) desktopConversationPeers(lanPeers, messages, rememberedPeers) else active
    val selected = selectedDirectPeer?.takeIf { direct }?.let { recipient ->
        choices.firstOrNull { desktopConversationKey(it) == desktopConversationKey(recipient) }
    }
    val key = if (direct) desktopConversationKey(selected) else desktopConversationKey(scope)
    val hasTarget = if (direct) desktopDirectConversationTarget(active, selected) != null else active.isNotEmpty()
    val attachment = attachmentPath.takeIf { it.isNotBlank() }?.let(::File)
    val inspection = rememberDesktopFilesInspection(listOfNotNull(attachment))
    val blocker = desktopMessageBlocker(draft, inspection, credentialsReady, scope, selected, hasTarget, receiverActive, globalLanJoined, connectionIssue)
    val canSend = !messageBusy && blocker == null && (draft.isNotBlank() || attachment != null)
    val scoped = desktopMessagesForPeer(messages, scope, selected?.ip, selected?.let(::desktopConversationPeerId))
    var choosing by remember(scope) { mutableStateOf(false) }
    var showDownloads by remember(scope) { mutableStateOf(false) }
    var searching by remember(key) { mutableStateOf(false) }
    var query by remember(key) { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    val editorFocus = remember { FocusRequester() }
    fun closeSearch() { searching = false; query = ""; editorFocus.requestFocus() }
    val searchBusy = discoveryPhase == DesktopTaskPhase.STARTING || discoveryPhase == DesktopTaskPhase.RUNNING
    val fieldLabel = if (direct) selected?.let { it.label.ifBlank { it.ip } } ?: desktopCopy("Elegir equipo", "Select device")
        else if (globalLanJoined) desktopCopy("Canal activo", "Channel active") else desktopCopy("Canal inactivo", "Channel inactive")
    val subtitle = if (direct) selected?.ip?.let { it + if (!hasTarget) desktopCopy(" · sin conexión", " · offline") else "" }
        ?: if (choices.isEmpty()) desktopCopy("Busca equipos en tu red", "Find devices on your network") else desktopCopy("Ver conversaciones", "View conversations")
        else if (active.size == 1) desktopCopy("1 destinatario", "1 recipient") else desktopCopy("${active.size} destinatarios", "${active.size} recipients")
    if (choosing) DesktopConversationPicker(
        direct, choices, selected, unreadCounts, searchBusy, discoveryStatus, onRefreshLan, onSelect = {
            onSelectDirectPeer(it)
            choosing = false
        }, onDismiss = { choosing = false }
    )
    if (showDownloads) DesktopDownloadSettings(autoDownloadChannelFiles, onAutoDownloadChannelFilesChange,
        receiverActive, onOpenReceive) { showDownloads = false }
    val results = remember(scoped, query) { desktopChatSearch(scoped, query).asReversed() }
    BoxWithConstraints(Modifier.fillMaxSize().onPreviewKeyEvent { event ->
        when {
            event.key == Key.F && event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed -> {
                if (event.type == KeyEventType.KeyDown) {
                    if (searching) searchFocus.requestFocus() else searching = true
                }
                true
            }
            event.key == Key.Escape && searching -> {
                if (event.type == KeyEventType.KeyDown) closeSearch()
                true
            }
            else -> false
        }
    }) {
        // Preserve a usable scroll surface even at large font scales and tiny window heights.
        val compact = maxHeight < 480.dp
        val narrowChannel = !direct && maxWidth < (300 * LocalDensity.current.fontScale).dp
        val fallback = maxHeight < 270.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
        val scroll = rememberScrollState()
        val parent = if (fallback) Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 10.dp) else Modifier.fillMaxSize()
        Column(parent, verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
            if (searching) {
                LaunchedEffect(Unit) { searchFocus.requestFocus() }
                OutlinedTextField(query, { query = it }, singleLine = true, label = { Text(desktopCopy("Buscar en esta conversación", "Search this conversation")) },
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus), shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(results.size.toString(), style = MaterialTheme.typography.caption)
                            IconButton(::closeSearch, modifier = Modifier.semantics { contentDescription = desktopCopy("Cerrar búsqueda", "Close search") }) {
                                WorkspaceIcon(WorkspaceGlyph.CLOSE, Modifier.size(18.dp), qetaraTeal)
                            }
                        }
                    })
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ choosing = true }, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 3.dp)) {
                        WorkspaceIcon(WorkspaceGlyph.DEVICES, Modifier.size(20.dp), qetaraTeal)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            val audience = when {
                                !narrowChannel -> subtitle
                                !globalLanJoined -> desktopCopy("Sin unirte", "Not joined")
                                active.size == 1 -> desktopCopy("1 equipo", "1 device")
                                else -> desktopCopy("${active.size} equipos", "${active.size} devices")
                            }
                            Text(if (narrowChannel) desktopCopy("Canal", "Channel") else fieldLabel,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.subtitle2, color = qetaraInk)
                            Text(audience, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.caption, color = qetaraMuted)
                        }
                        if (direct && selected != null) Text(desktopCopy("Cambiar", "Change"))
                    }
                    if (!direct) TextButton({ showDownloads = true }) {
                        if (narrowChannel) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(desktopCopy("Descargas", "Downloads"), style = MaterialTheme.typography.subtitle2)
                                Text(if (autoDownloadChannelFiles) desktopCopy("Automáticas", "Automatic") else desktopCopy("Manuales", "Manual"),
                                    style = MaterialTheme.typography.caption)
                            }
                        } else {
                            Text(if (autoDownloadChannelFiles) desktopCopy("Descarga automática", "Auto-download") else desktopCopy("Descarga manual", "Manual download"))
                        }
                    }
                    if (direct && choices.isEmpty()) TextButton({
                        onRefreshLan()
                        choosing = true
                    }, enabled = !searchBusy) { Text(if (searchBusy) desktopCopy("Buscando…", "Searching…") else desktopCopy("Buscar equipos", "Find devices")) }
                    IconButton({ searching = true }, Modifier.size(40.dp).semantics { contentDescription = desktopCopy("Buscar en el chat (Ctrl + F)", "Search chat (Ctrl + F)") }) {
                        WorkspaceIcon(WorkspaceGlyph.SEARCH, Modifier.size(20.dp), qetaraTeal)
                    }
                }
            }
            key(key) {
                DesktopChatHistory(results, query, direct, if (fallback) Modifier.height(165.dp) else Modifier.weight(1f)) { entry ->
                    val offer = remember(entry.message) { decodeDesktopChannelFileOffer(entry.message) }
                    val downloadState = offer?.let { channelRequestStatuses[DesktopChannelOfferKey(entry.peerAddress, it.id)] }
                    DesktopChatMessageRow(entry, offer, downloadState, receiverActive, onOpenReceive) { onDownloadChannelFileOffer(entry) }
                }
            }
            val publicationBlocked = !direct && attachment != null && !receiverActive && onOpenReceive != null
            key(key) {
                DesktopChatEditor(draft, onDraftChange, attachment, onChooseAttachment, onClearAttachment,
                    direct, compact, canSend, messageBusy, messagePhase, editorFocus, { onSend(scope) }, onCancelSend)
            }
            val feedback = when {
                messageBusy -> status
                messagePhase == DesktopTaskPhase.ERROR && blocker != null && status != blocker -> "$status $blocker"
                blocker != null -> blocker
                !direct && attachment != null -> desktopCopy("Mantén Recibir activo para que puedan descargar el archivo.", "Keep receiving on so others can download the file.")
                else -> status
            }
            val error = !messageBusy && (desktopMessageIssue(draft) != null ||
                (inspection.details?.any { it.problem != null } == true) || messagePhase == DesktopTaskPhase.ERROR)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DesktopChatFeedback(feedback, error, Modifier.weight(1f))
                if (!messageBusy && publicationBlocked) TextButton({ onOpenReceive?.invoke() }) { Text(desktopCopy("Ir a Recibir", "Go to Receive")) }
            }
        }
        if (fallback && scroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(scroll),
            Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

// Chat, Channel and Flash use reverseLayout with stable item keys. Capture the reading
// position before new rows are laid out. A synchronous scroll here would force a second
// measure while Compose is still applying the pending rows of a completed batch.
@Composable
internal fun LazyListState.followNewestMessage(newest: Any?): Boolean {
    val atBottom = !canScrollBackward
    val follow = remember(this, newest) { atBottom && !isScrollInProgress }
    LaunchedEffect(this, newest) {
        if (follow && newest != null && !isScrollInProgress) requestScrollToItem(0)
    }
    return atBottom
}

@Composable
private fun DesktopChatHistory(
    messages: List<DesktopChatEntry>, query: String, direct: Boolean, modifier: Modifier,
    row: @Composable (DesktopChatEntry) -> Unit
) {
    val list = rememberLazyListState()
    val newest = messages.firstOrNull()?.rowKey
    val atBottom = list.followNewestMessage(newest)
    var seen by remember { mutableStateOf(newest) }
    LaunchedEffect(query) { list.requestScrollToItem(0) }
    LaunchedEffect(atBottom, newest) { if (atBottom) seen = newest }
    Surface(modifier = modifier.fillMaxWidth(), color = qetaraCanvas, shape = RoundedCornerShape(12.dp)) {
        Box(Modifier.fillMaxSize()) {
            if (messages.isEmpty()) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(when {
                        maxHeight < 100.dp -> if (query.isBlank()) desktopCopy("Sin mensajes", "No messages") else desktopCopy("Sin coincidencias", "No matches")
                        query.isNotBlank() -> desktopCopy("Sin coincidencias en esta conversación.", "No matches in this conversation.")
                        direct -> desktopCopy("Todavía no hay mensajes. Escribe o arrastra un archivo.", "No messages yet. Write a message or drop a file here.")
                        else -> desktopCopy("Los mensajes y archivos se comparten con los equipos del canal.", "Everyone in the channel can see the messages and files you share.")
                    }, modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.body2, color = qetaraMuted)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(end = 10.dp), state = list, reverseLayout = true,
                    contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top)) {
                    items(messages, key = { it.rowKey }) { row(it) }
                }
                if (list.canScrollForward || list.canScrollBackward) VerticalScrollbar(rememberScrollbarAdapter(list),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(), reverseLayout = true)
                if (!atBottom) Button({ list.requestScrollToItem(0) },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(if (newest != seen) desktopCopy("Nuevos mensajes ↓", "New messages ↓") else desktopCopy("Ir al último ↓", "Go to latest ↓"), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
    }
}

@Composable
private fun DesktopChatEditor(
    text: String, onChange: (String) -> Unit, attachment: File?, onChoose: () -> Unit, onRemove: () -> Unit,
    direct: Boolean, compact: Boolean, canSend: Boolean, busy: Boolean, phase: DesktopTaskPhase,
    editor: FocusRequester, onSend: () -> Unit, onCancel: (() -> Unit)?
) {
    var held by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    val invalid = desktopMessageIssue(text) != null
    LaunchedEffect(text, attachment, busy) { armed = false }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(text, {
            armed = false
            onChange(it)
        }, label = { Text(if (direct) desktopCopy("Mensaje", "Message") else desktopCopy("Mensaje para el canal", "Message the channel")) },
            shape = RoundedCornerShape(10.dp), maxLines = if (compact) 2 else 4, isError = invalid,
            modifier = Modifier.weight(1f).focusRequester(editor).onFocusChanged {
                if (!it.isFocused) { held = false; armed = false }
            }.onPreviewKeyEvent { event ->
                val shortcut = event.isCtrlPressed && !event.isShiftPressed && !event.isMetaPressed && !event.isAltPressed
                when {
                    event.key != Key.Enter -> false
                    event.type == KeyEventType.KeyDown -> {
                        if (!held) { held = true; armed = shortcut && canSend }
                        shortcut
                    }
                    event.type == KeyEventType.KeyUp -> {
                        val send = armed && canSend
                        val consumed = armed || shortcut
                        held = false
                        armed = false
                        if (send) onSend()
                        consumed
                    }
                    else -> false
                }
            })
        if (busy && onCancel != null) {
            OutlinedButton(onCancel, enabled = phase != DesktopTaskPhase.STOPPING, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(if (phase == DesktopTaskPhase.STOPPING) desktopCopy("Cancelando…", "Canceling…") else desktopCopy("Cancelar envío", "Cancel transfer"))
            }
        } else Button(onSend, enabled = canSend, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 44.dp),
            elevation = ButtonDefaults.elevation(0.dp)) { Text(if (busy) desktopCopy("Enviando…", "Sending…") else desktopCopy("Enviar", "Send")) }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onChoose, contentPadding = PaddingValues(horizontal = 6.dp)) {
            WorkspaceIcon(WorkspaceGlyph.FILE, Modifier.size(18.dp), qetaraTeal)
            Spacer(Modifier.width(4.dp))
            Text(if (attachment == null) desktopCopy("Adjuntar", "Attach") else desktopCopy("Cambiar", "Change"))
        }
        if (attachment != null) {
            Text(attachment.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.body2)
            TextButton(onRemove, contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics { contentDescription = desktopCopy("Quitar ${attachment.name}", "Remove ${attachment.name}") }) { Text(desktopCopy("Quitar", "Remove")) }
        } else {
            Text(desktopCopy("Ctrl + Enter envía · Enter añade una línea", "Ctrl + Enter sends · Enter adds a line"), Modifier.weight(1f),
                color = qetaraMuted, style = MaterialTheme.typography.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text("${text.trim().length}/$MAX_MESSAGE_CHARS", style = MaterialTheme.typography.caption,
            color = if (invalid) MaterialTheme.colors.error else qetaraMuted)
    }
}

@Composable
private fun DesktopChatFeedback(feedback: String, error: Boolean, modifier: Modifier) {
    var expanded by remember(feedback) { mutableStateOf(false) }
    var overflow by remember(feedback) { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(feedback, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.caption, color = if (error) MaterialTheme.colors.error else qetaraMuted,
            maxLines = 2, overflow = TextOverflow.Ellipsis, onTextLayout = { overflow = it.hasVisualOverflow })
        if (overflow) TextButton({ expanded = true }) { Text(desktopCopy("Ver más", "Show more")) }
    }
    if (expanded) DesktopActionDialog(title = desktopCopy("Detalles del mensaje", "Message details"), onDismissRequest = { expanded = false }, text = {
        SelectionContainer { Text(feedback) }
    }, confirmButton = { TextButton({ expanded = false }) { Text(desktopCopy("Cerrar", "Close")) } })
}

@Composable
private fun DesktopConversationPicker(
    direct: Boolean, peers: List<DesktopLanPeer>, selected: DesktopLanPeer?, unread: Map<String, Int>,
    busy: Boolean, status: String, onRefresh: () -> Unit, onSelect: (DesktopLanPeer) -> Unit, onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val choices = peers.filter { it.label.contains(query.trim(), true) || it.ip.contains(query.trim()) }
    DesktopActionDialog(
        onDismissRequest = onDismiss, maxWidth = 580.dp,
        title = if (direct) desktopCopy("Conversaciones", "Conversations") else desktopCopy("Equipos del Canal Wi-Fi", "Wi-Fi channel devices"),
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (peers.isNotEmpty()) OutlinedTextField(query, { query = it }, label = { Text(desktopCopy("Nombre o IP", "Name or IP")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                if (choices.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        choices.forEach { peer ->
                            val id = desktopConversationKey(peer)
                            DesktopLanPeerRow(peer, selected = direct && id == desktopConversationKey(selected),
                                onClick = if (direct) ({ onSelect(peer) }) else null, unreadCount = unread[id] ?: 0)
                        }
                    }
                } else Text(if (query.isNotBlank()) desktopCopy("Sin coincidencias.", "No matches.") else desktopCopy("No hay equipos disponibles.", "No devices available."), color = qetaraMuted)
                Text(status, style = MaterialTheme.typography.caption, color = qetaraMuted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (peers.none { it.sessionActive }) Text(desktopCopy("Comprueba la red local y el puerto. Si usas una VPN, revisa si permite acceso a la red local.", "Check the local network and port. If you use a VPN, check whether it allows local network access."),
                    color = qetaraMuted, style = MaterialTheme.typography.caption)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(desktopCopy("Cerrar", "Close")) } },
        confirmButton = { OutlinedButton(onRefresh, enabled = !busy) { Text(if (busy) desktopCopy("Buscando…", "Searching…") else desktopCopy("Buscar equipos", "Find devices")) } })
}

@Composable
private fun DesktopDownloadSettings(
    enabled: Boolean, onChange: (Boolean) -> Unit, receiving: Boolean, onReceive: (() -> Unit)?, onDismiss: () -> Unit
) {
    DesktopActionDialog(onDismissRequest = onDismiss,
        title = desktopCopy("Descargas del Canal Wi-Fi", "Wi-Fi channel downloads"),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().toggleable(enabled, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Checkbox(enabled, onCheckedChange = null)
                    Text(desktopCopy("Descargar archivos nuevos automáticamente", "Download new files automatically"), style = MaterialTheme.typography.subtitle2)
                }
                Text(desktopCopy("Se aplica a ofertas nuevas mientras sigas en el canal y tengas Recibir activo. Al desactivar la opción se retiran las solicitudes automáticas pendientes. Un archivo ya solicitado puede seguir llegando.", "This applies to new offers while you’re in the channel with receiving on. Turning it off removes pending automatic requests. A file you already requested may still arrive."),
                    style = MaterialTheme.typography.body2)
                if (!receiving && onReceive != null) TextButton({ onDismiss(); onReceive() }) { Text(desktopCopy("Ir a Recibir", "Go to Receive")) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(desktopCopy("Listo", "Done")) } })
}

internal fun desktopChatSearch(messages: List<DesktopChatEntry>, query: String): List<DesktopChatEntry> {
    val needle = query.searchKey()
    if (needle.isEmpty()) return messages
    return messages.filter { entry ->
        needle in entry.peerLabel.searchKey() || needle in entry.peerAddress ||
            needle in (decodeDesktopChannelFileOffer(entry.message)?.fileName ?: entry.message).searchKey()
    }
}

@Composable
private fun DesktopChatMessageRow(
    entry: DesktopChatEntry, offer: DesktopChannelFileOffer?, request: DesktopChannelRequestStatus?,
    receiverActive: Boolean, onReceive: (() -> Unit)?, onDownload: () -> Unit
) {
    val outgoing = entry.direction == DesktopChatDirection.OUTGOING
    var copyResult by remember(entry.rowKey) { mutableStateOf<Boolean?>(null) }
    var repeatRequest by remember(entry.rowKey) { mutableStateOf(false) }
    LaunchedEffect(copyResult) { if (copyResult != null) { delay(2500); copyResult = null } }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start) {
        Surface(modifier = Modifier.widthIn(max = 650.dp).fillMaxWidth(if (offer == null) .88f else .96f),
            shape = if (outgoing) RoundedCornerShape(12.dp, 12.dp, 3.dp, 12.dp) else RoundedCornerShape(12.dp, 12.dp, 12.dp, 3.dp),
            color = if (outgoing) qetaraMist else qetaraCanvasElevated,
            border = BorderStroke(1.dp, if (entry.isError) MaterialTheme.colors.error.copy(alpha = .48f) else qetaraLine)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val label = if (outgoing) desktopCopy("Tú", "You") else entry.peerLabel.ifBlank { entry.peerAddress }
                    Text("$label · ${entry.timestamp}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.caption,
                        fontWeight = FontWeight.SemiBold, color = if (entry.isError) MaterialTheme.colors.error else qetaraTeal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (offer == null) {
                        if (copyResult != null) Text(if (copyResult == true) desktopCopy("Copiado", "Copied") else desktopCopy("No se pudo copiar", "Could not copy"),
                            color = if (copyResult == true) qetaraTeal else MaterialTheme.colors.error,
                            style = MaterialTheme.typography.caption, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        IconButton({ copyResult = runCatching { copyToClipboard(entry.message) }.isSuccess },
                            Modifier.size(34.dp).semantics { contentDescription = desktopCopy("Copiar mensaje de $label", "Copy message from $label") }) {
                            WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(17.dp), qetaraTeal)
                        }
                    }
                }
                if (offer == null) SelectionContainer { Text(entry.message, style = MaterialTheme.typography.body2, color = qetaraInk) }
                else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkspaceIcon(WorkspaceGlyph.FILE, Modifier.size(20.dp), qetaraMuted)
                        Column(Modifier.weight(1f)) {
                            Text(offer.fileName, style = MaterialTheme.typography.body2, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                            Text(if (offer.fileSizeBytes >= 0L) formatBytes(offer.fileSizeBytes) else desktopCopy("Tamaño no disponible", "Size unavailable"),
                                style = MaterialTheme.typography.caption, color = qetaraMuted)
                        }
                        if (!outgoing) {
                            val accepted = request?.phase == DesktopChannelRequestPhase.REQUESTED
                            if (!receiverActive && onReceive != null) {
                                TextButton(onReceive) { Text(desktopCopy("Ir a Recibir", "Go to Receive")) }
                            } else {
                                OutlinedButton({ if (accepted) repeatRequest = true else onDownload() },
                                    enabled = request?.phase != DesktopChannelRequestPhase.QUEUED && request?.phase != DesktopChannelRequestPhase.REQUESTING
                                ) { Text(if (accepted) desktopCopy("Volver a solicitar", "Request again") else desktopCopy("Descargar", "Download")) }
                            }
                        }
                    }
                    if (!outgoing && request != null) Text(request.detail, style = MaterialTheme.typography.caption,
                        color = if (request.phase == DesktopChannelRequestPhase.MANUAL) MaterialTheme.colors.error else qetaraMuted)
                }
            }
        }
    }
    if (repeatRequest) DesktopActionDialog(onDismissRequest = { repeatRequest = false },
        title = desktopCopy("¿Solicitar otra copia?", "Request another copy?"),
        text = { Text(desktopCopy("La primera solicitud fue aceptada. Comprueba en Recibir si el archivo llegó antes de pedirlo de nuevo.", "The first request was accepted. Check Receive to see if the file arrived before requesting it again.")) },
        dismissButton = { TextButton({ repeatRequest = false }) { Text(desktopCopy("Cancelar", "Cancel")) } },
        confirmButton = { TextButton({ repeatRequest = false; onDownload() }) { Text(desktopCopy("Volver a solicitar", "Request again")) } })
}
