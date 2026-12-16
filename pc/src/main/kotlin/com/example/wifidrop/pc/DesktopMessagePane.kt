package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import kotlinx.coroutines.launch

@Composable
internal fun DesktopChatTabs(
    scope: DesktopChatScope, unread: Map<String, Int>, joined: Boolean,
    onDirect: () -> Unit, onChannel: () -> Unit, onLeave: () -> Unit
) {
    val direct = unread.filterKeys { it.startsWith("DIRECT:") }.values.sum()
    val channel = unread[desktopConversationKey(DesktopChatScope.GLOBAL_LAN)] ?: 0
    fun count(n: Int) = if (n > 0) " ($n)" else ""
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (tab in DesktopChatScope.entries) {
            val selected = scope == tab
            val label = if (tab == DesktopChatScope.DIRECT) "Chat directo" + count(direct) else (if (joined) "Canal Wi-Fi" else "Unirme al canal") + count(channel)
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
        if (joined) TextButton(onLeave) { Text("Salir del canal") }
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
    val fieldLabel = if (direct) selected?.let { it.label.ifBlank { it.ip } } ?: "Elegir equipo"
        else if (globalLanJoined) "Canal activo" else "Canal inactivo"
    val subtitle = if (direct) selected?.ip?.let { it + if (!hasTarget) " · sin conexión" else "" }
        ?: if (choices.isEmpty()) "Busca equipos en tu red" else "Ver conversaciones"
        else if (active.size == 1) "1 destinatario" else "${active.size} destinatarios"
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
        val fallback = maxHeight < 270.dp
        val scroll = rememberScrollState()
        val parent = if (fallback) Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 10.dp) else Modifier.fillMaxSize()
        Column(parent, verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
            if (searching) {
                LaunchedEffect(Unit) { searchFocus.requestFocus() }
                OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Buscar en esta conversación") },
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus), shape = RoundedCornerShape(10.dp),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(results.size.toString(), style = MaterialTheme.typography.caption)
                            IconButton(::closeSearch, modifier = Modifier.semantics { contentDescription = "Cerrar búsqueda" }) {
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
                            Text(fieldLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.subtitle2, color = qetaraInk)
                            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.caption, color = qetaraMuted)
                        }
                        if (direct && selected != null) Text("Cambiar")
                    }
                    if (!direct) TextButton({ showDownloads = true }) {
                        Text(if (autoDownloadChannelFiles) "Descarga automática" else "Descarga manual")
                    }
                    if (direct && choices.isEmpty()) TextButton({
                        onRefreshLan()
                        choosing = true
                    }, enabled = !searchBusy) { Text(if (searchBusy) "Buscando…" else "Buscar equipos") }
                    IconButton({ searching = true }, Modifier.size(40.dp).semantics { contentDescription = "Buscar en el chat (Ctrl + F)" }) {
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
                !direct && attachment != null -> "Mantén Recibir activo para que puedan descargar el archivo."
                else -> status
            }
            val error = !messageBusy && (desktopMessageIssue(draft) != null ||
                (inspection.details?.any { it.problem != null } == true) || messagePhase == DesktopTaskPhase.ERROR)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DesktopChatFeedback(feedback, error, Modifier.weight(1f))
                if (!messageBusy && publicationBlocked) TextButton({ onOpenReceive?.invoke() }) { Text("Ir a Recibir") }
            }
        }
        if (fallback && scroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(scroll),
            Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
private fun DesktopChatHistory(
    messages: List<DesktopChatEntry>, query: String, direct: Boolean, modifier: Modifier,
    row: @Composable (DesktopChatEntry) -> Unit
) {
    val list = rememberLazyListState()
    val coroutine = rememberCoroutineScope()
    val atBottom by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0 } }
    val newest = messages.firstOrNull()?.rowKey
    var seen by remember { mutableStateOf(newest) }
    LaunchedEffect(query) { list.scrollToItem(0) }
    LaunchedEffect(atBottom, newest) { if (atBottom) seen = newest }
    Surface(modifier = modifier.fillMaxWidth(), color = qetaraCanvas, shape = RoundedCornerShape(12.dp)) {
        Box(Modifier.fillMaxSize()) {
            if (messages.isEmpty()) {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(when {
                        maxHeight < 100.dp -> if (query.isBlank()) "Sin mensajes" else "Sin coincidencias"
                        query.isNotBlank() -> "Sin coincidencias en esta conversación."
                        direct -> "Todavía no hay mensajes. Escribe o arrastra un archivo."
                        else -> "Los mensajes y archivos se comparten con los equipos del canal."
                    }, modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.body2, color = qetaraMuted)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(end = 10.dp), state = list, reverseLayout = true,
                    contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top)) {
                    items(messages, key = { it.rowKey }) { row(it) }
                }
                if (list.canScrollForward || list.canScrollBackward) VerticalScrollbar(rememberScrollbarAdapter(list),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(), reverseLayout = true)
                if (!atBottom) Button({ coroutine.launch { list.scrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(if (newest != seen) "Nuevos mensajes ↓" else "Ir al último ↓", Modifier.semantics { liveRegion = LiveRegionMode.Polite })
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
        }, label = { Text(if (direct) "Mensaje" else "Mensaje para el canal") },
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
                Text(if (phase == DesktopTaskPhase.STOPPING) "Cancelando…" else "Cancelar envío")
            }
        } else Button(onSend, enabled = canSend, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 44.dp),
            elevation = ButtonDefaults.elevation(0.dp)) { Text(if (busy) "Enviando…" else "Enviar") }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onChoose, contentPadding = PaddingValues(horizontal = 6.dp)) {
            WorkspaceIcon(WorkspaceGlyph.FILE, Modifier.size(18.dp), qetaraTeal)
            Spacer(Modifier.width(4.dp))
            Text(if (attachment == null) "Adjuntar" else "Cambiar")
        }
        if (attachment != null) {
            Text(attachment.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.body2)
            TextButton(onRemove, contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.semantics { contentDescription = "Quitar ${attachment.name}" }) { Text("Quitar") }
        } else {
            Text("Ctrl + Enter envía · Enter añade una línea", Modifier.weight(1f),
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
        if (overflow) TextButton({ expanded = true }) { Text("Ver más") }
    }
    if (expanded) AlertDialog(onDismissRequest = { expanded = false }, text = {
        SelectionContainer { Text(feedback, Modifier.verticalScroll(rememberScrollState())) }
    }, confirmButton = { TextButton({ expanded = false }) { Text("Cerrar") } })
}

@Composable
private fun DesktopConversationPicker(
    direct: Boolean, peers: List<DesktopLanPeer>, selected: DesktopLanPeer?, unread: Map<String, Int>,
    busy: Boolean, status: String, onRefresh: () -> Unit, onSelect: (DesktopLanPeer) -> Unit, onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val choices = peers.filter { it.label.contains(query.trim(), true) || it.ip.contains(query.trim()) }
    AlertDialog(onDismissRequest = onDismiss, modifier = Modifier.widthIn(max = 580.dp),
        shape = RoundedCornerShape(16.dp), backgroundColor = qetaraCanvasElevated,
        title = { Text(if (direct) "Conversaciones" else "Equipos del Canal Wi-Fi") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (peers.isNotEmpty()) OutlinedTextField(query, { query = it }, label = { Text("Nombre o IP") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                if (choices.isNotEmpty()) {
                    val scroll = rememberScrollState()
                    Box(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 270.dp)) {
                        Column(Modifier.verticalScroll(scroll).fillMaxWidth().padding(end = 10.dp).selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            choices.forEach { peer ->
                                val id = desktopConversationKey(peer)
                                DesktopLanPeerRow(peer, selected = direct && id == desktopConversationKey(selected),
                                    onClick = if (direct) ({ onSelect(peer) }) else null, unreadCount = unread[id] ?: 0)
                            }
                        }
                        if (scroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                    }
                } else Text(if (query.isNotBlank()) "Sin coincidencias." else "No hay equipos disponibles.", color = qetaraMuted)
                Text(status, style = MaterialTheme.typography.caption, color = qetaraMuted, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (peers.none { it.sessionActive }) Text("Comprueba la red local y el puerto. Si usas una VPN, revisa si permite acceso a la red local.",
                    color = qetaraMuted, style = MaterialTheme.typography.caption)
            }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cerrar") } },
        confirmButton = { OutlinedButton(onRefresh, enabled = !busy) { Text(if (busy) "Buscando…" else "Buscar equipos") } })
}

@Composable
private fun DesktopDownloadSettings(
    enabled: Boolean, onChange: (Boolean) -> Unit, receiving: Boolean, onReceive: (() -> Unit)?, onDismiss: () -> Unit
) {
    AlertDialog(onDismissRequest = onDismiss, shape = RoundedCornerShape(16.dp), backgroundColor = qetaraCanvasElevated,
        title = { Text("Descargas del Canal Wi-Fi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().toggleable(enabled, role = Role.Checkbox, onValueChange = onChange).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Checkbox(enabled, onCheckedChange = null)
                    Text("Descargar archivos nuevos automáticamente", style = MaterialTheme.typography.subtitle2)
                }
                Text("Se aplica a ofertas nuevas mientras sigas en el canal y tengas Recibir activo. Al desactivar la opción se retiran las solicitudes automáticas pendientes. Un archivo ya solicitado puede seguir llegando.",
                    style = MaterialTheme.typography.body2)
                if (!receiving && onReceive != null) TextButton({ onDismiss(); onReceive() }) { Text("Ir a Recibir") }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Listo") } })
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
                    val label = if (outgoing) "Tú" else entry.peerLabel.ifBlank { entry.peerAddress }
                    Text("$label · ${entry.timestamp}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.caption,
                        fontWeight = FontWeight.SemiBold, color = if (entry.isError) MaterialTheme.colors.error else qetaraTeal,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (offer == null) {
                        if (copyResult != null) Text(if (copyResult == true) "Copiado" else "No se pudo copiar",
                            color = if (copyResult == true) qetaraTeal else MaterialTheme.colors.error,
                            style = MaterialTheme.typography.caption, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        IconButton({ copyResult = runCatching { copyToClipboard(entry.message) }.isSuccess },
                            Modifier.size(34.dp).semantics { contentDescription = "Copiar mensaje de $label" }) {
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
                            Text(if (offer.fileSizeBytes >= 0L) formatBytes(offer.fileSizeBytes) else "Tamaño no disponible",
                                style = MaterialTheme.typography.caption, color = qetaraMuted)
                        }
                        if (!outgoing) {
                            val accepted = request?.phase == DesktopChannelRequestPhase.REQUESTED
                            if (!receiverActive && onReceive != null) {
                                TextButton(onReceive) { Text("Ir a Recibir") }
                            } else {
                                OutlinedButton({ if (accepted) repeatRequest = true else onDownload() },
                                    enabled = request?.phase != DesktopChannelRequestPhase.QUEUED && request?.phase != DesktopChannelRequestPhase.REQUESTING
                                ) { Text(if (accepted) "Volver a solicitar" else "Descargar") }
                            }
                        }
                    }
                    if (!outgoing && request != null) Text(request.detail, style = MaterialTheme.typography.caption,
                        color = if (request.phase == DesktopChannelRequestPhase.MANUAL) MaterialTheme.colors.error else qetaraMuted)
                }
            }
        }
    }
    if (repeatRequest) AlertDialog(onDismissRequest = { repeatRequest = false },
        title = { Text("¿Solicitar otra copia?") },
        text = { Text("La primera solicitud fue aceptada. Comprueba en Recibir si el archivo llegó antes de pedirlo de nuevo.") },
        dismissButton = { TextButton({ repeatRequest = false }) { Text("Cancelar") } },
        confirmButton = { TextButton({ repeatRequest = false; onDownload() }) { Text("Volver a solicitar") } })
}
