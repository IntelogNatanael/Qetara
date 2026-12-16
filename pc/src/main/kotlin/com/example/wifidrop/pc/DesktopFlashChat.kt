package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifidrop.protocol.flash.FlashPeer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The compact workspace temporarily removes the conversation while the editor is open.
// Own the scroll state one level above it, for the lifetime of this receiver and session.
@Stable
internal class FlashReadingPosition {
    val list = LazyListState()
    var allDevices by mutableStateOf(false)
    var lastRead by mutableStateOf<String?>(null)
}

@Composable
internal fun rememberFlashReadingPosition(state: DesktopFlashUiState): FlashReadingPosition {
    val receiver = state.receiverSelection
    return remember(state.session.localId, receiver?.id, receiver?.address, receiver?.port) { FlashReadingPosition() }
}

@Composable
internal fun FlashConversationPane(
    controller: DesktopFlashController,
    reading: FlashReadingPosition,
    recent: List<DesktopFlashTransfer>,
    peers: List<FlashPeer>,
    searchOpen: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onChoose: (FlashPeer) -> Unit,
    onFind: () -> Unit,
    onOpen: (DesktopFlashTransfer) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = controller.state
    // Losing a beacon does not switch to somebody else's conversation.
    val target = state.receiverSelection
    val allDevices = reading.allDevices
    val scope = target?.takeUnless { allDevices }
    val otherCount = remember(recent, target) {
        if (target == null) 0 else recent.count { it.peer?.sameFlashEndpoint(target) != true }
    }
    val visible = remember(recent, scope, query) { flashConversation(recent, scope, query) }
    val focus = remember { FocusRequester() }
    val list = reading.list
    val coroutine = rememberCoroutineScope()
    val atBottom = !list.canScrollBackward
    val newest = visible.firstOrNull()?.id
    // Take the reading position before the keyed list remeasures. Follow the live end,
    // but leave the first visible message anchored when the reader has scrolled up.
    val follow = remember(reading, newest) { atBottom && !list.isScrollInProgress }
    LaunchedEffect(searchOpen) { if (searchOpen) focus.requestFocus() }
    LaunchedEffect(reading, newest) {
        if (follow && !list.isScrollInProgress && newest != null) list.scrollToItem(0)
    }
    LaunchedEffect(reading, atBottom, newest) { if (atBottom) reading.lastRead = newest }
    Surface(modifier, color = qetaraCanvasElevated, contentColor = qetaraInk,
        shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, qetaraLine)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                WorkspaceIcon(WorkspaceGlyph.CHAT, Modifier.size(20.dp), color = qetaraTeal)
                Spacer(Modifier.width(8.dp))
                Text(flashCopy("Conversación", "Conversation"), modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.SemiBold)
                IconButton(onToggleSearch, modifier = Modifier.size(40.dp).semantics {
                    contentDescription = if (searchOpen) flashCopy("Cerrar búsqueda", "Close search")
                        else flashCopy("Buscar en la conversación (Ctrl + F)", "Search conversation (Ctrl + F)")
                }) { WorkspaceIcon(if (searchOpen) WorkspaceGlyph.CLOSE else WorkspaceGlyph.SEARCH, Modifier.size(20.dp), qetaraTeal) }
            }
            if (searchOpen) {
                OutlinedTextField(query, onQuery, singleLine = true, shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text(flashCopy("Mensaje, archivo o equipo", "Message, file or device")) })
            }
            if (recent.isNotEmpty() || searchOpen) {
                Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
                    val title = scope?.displayName() ?: flashCopy("Todos los equipos", "All devices")
                    Column(Modifier.weight(1f)) {
                        Text("$title · ${visible.size}", style = MaterialTheme.typography.caption, color = qetaraMuted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (scope != null) Text(scope.endpoint(), style = MaterialTheme.typography.caption, color = qetaraMuted)
                    }
                    if (target != null && (otherCount > 0 || allDevices)) {
                        TextButton({ reading.allDevices = !allDevices }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(if (allDevices) flashCopy("Solo receptor", "Receiver only") else flashCopy("Ver todos (+$otherCount)", "All (+$otherCount)"),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                    }
                }
            }
            Divider(color = qetaraLine)
            if (visible.isEmpty()) {
                FlashEmptyConversation(state, peers, query, onChoose, onFind, onToggleSearch)
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    // Stable keys and reverseLayout keep the reading position when a new message arrives.
                    LazyColumn(Modifier.fillMaxSize().padding(end = 10.dp), state = list, reverseLayout = true,
                        contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top)) {
                        items(visible, key = { it.id }) { entry ->
                            val recipient = entry.peer?.let { peer -> peers.firstOrNull { it.sameFlashEndpoint(peer) } }
                            FlashMessageBubble(entry, controller, recipient, scope != null, onChoose, onFind) { onOpen(entry) }
                        }
                    }
                    if (list.canScrollForward || list.canScrollBackward) {
                        VerticalScrollbar(rememberScrollbarAdapter(list), modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                            reverseLayout = true)
                    }
                }
                if (!atBottom) {
                    TextButton({ coroutine.launch { list.scrollToItem(0) } }, Modifier.fillMaxWidth()) {
                        Text(if (reading.lastRead != newest) flashCopy("Nuevos mensajes ↓", "New messages ↓")
                            else flashCopy("Ir al último ↓", "Go to latest ↓"),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashEmptyConversation(
    state: DesktopFlashUiState,
    peers: List<FlashPeer>,
    query: String,
    onChoose: (FlashPeer) -> Unit,
    onFind: () -> Unit,
    onCloseSearch: () -> Unit
) {
    val target = state.receiverSelection
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (query.isNotBlank()) {
            item {
                Text(flashCopy("Sin coincidencias", "No matches"), style = MaterialTheme.typography.subtitle2)
                TextButton(onCloseSearch) { Text(flashCopy("Quitar filtro", "Clear filter")) }
            }
        } else if (target == null && state.session.active) {
            item {
                Text(if (peers.isEmpty()) flashCopy("¿No aparece tu equipo?", "Device missing?")
                    else flashCopy("Elige con quién compartir", "Choose a device"), style = MaterialTheme.typography.subtitle2)
                if (peers.isEmpty()) Text(flashCopy("Activa Flash en ambos equipos. Si la VPN restringe la red local, revisa su configuración.",
                    "Turn on Flash on both devices. If your VPN restricts local network access, check its settings."),
                    style = MaterialTheme.typography.body2, color = qetaraMuted)
            }
            items(peers, key = { it.id + ":" + it.endpoint() }) { peer ->
                OutlinedButton({ onChoose(peer) }, enabled = !state.busy, shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    WorkspaceIcon(WorkspaceGlyph.DEVICES, Modifier.size(20.dp), color = qetaraTeal)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(peer.displayName(), style = MaterialTheme.typography.subtitle2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(peer.endpoint(), style = MaterialTheme.typography.caption, color = qetaraMuted)
                    }
                }
            }
            item { TextButton(onFind, enabled = !state.busy) { Text(flashCopy("Buscar otro equipo", "Find another device")) } }
        } else {
            item {
                Text(if (target != null) target.displayName() else flashCopy("Comparte en la red local", "Share on the local network"),
                    style = MaterialTheme.typography.subtitle2)
                Text(if (target != null) flashCopy("Aquí aparecerán los mensajes, archivos y confirmaciones.", "Messages, files and confirmations will appear here.")
                    else flashCopy("Activa Flash en ambos equipos. No necesitas una cuenta ni un PIN.", "Turn on Flash on both devices. No account or PIN required."),
                    style = MaterialTheme.typography.body2, color = qetaraMuted)
            }
        }
        if (query.isBlank()) item {
            Divider(color = qetaraLine)
            Spacer(Modifier.height(12.dp))
            Text(flashCopy("Compara el código en ambas pantallas en cada envío. El texto recibido se guarda también como archivo .txt.",
                "Compare the code on both screens for each transfer. Received messages are also saved as .txt files."),
                style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
    }
}

private val flashClockFormat = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashMessageBubble(
    entry: DesktopFlashTransfer,
    controller: DesktopFlashController,
    recipient: FlashPeer?,
    inThread: Boolean,
    onChoose: (FlashPeer) -> Unit,
    onFind: () -> Unit,
    onOpen: () -> Unit
) {
    val state = controller.state
    val time = remember(entry.createdAtMs) { Instant.ofEpochMilli(entry.createdAtMs).atZone(ZoneId.systemDefault()).format(flashClockFormat) }
    var copied by remember(entry.id) { mutableStateOf<Boolean?>(null) }
    var copyRevision by remember(entry.id) { mutableIntStateOf(0) }
    LaunchedEffect(copyRevision) {
        if (copied != null) { delay(3_000); copied = null }
    }
    val body = entry.textBody
    val name = entry.peerLabel.ifBlank { flashCopy("Equipo Flash", "Flash device") }
    val label = if (entry.outgoing) flashCopy("Tú → $name", "You → $name") else name
    val status = when {
        entry.receiptUnconfirmed -> flashCopy("Recibido · sin aviso al emisor", "Received · sender not notified")
        entry.phase == DesktopFlashPhase.CANCELLED -> flashCopy("Cancelado", "Cancelled")
        entry.phase == DesktopFlashPhase.FAILED -> flashCopy("Sin confirmar", "Unconfirmed")
        entry.outgoing -> flashCopy("Entrega confirmada", "Delivery confirmed")
        else -> flashCopy("Recibido", "Received")
    }
    val bubble = if (entry.outgoing) RoundedCornerShape(14.dp, 14.dp, 3.dp, 14.dp)
        else RoundedCornerShape(14.dp, 14.dp, 14.dp, 3.dp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (entry.outgoing) Alignment.End else Alignment.Start) {
        Surface(color = if (entry.outgoing) qetaraMist else qetaraCanvas, shape = bubble, contentColor = qetaraInk,
            modifier = Modifier.fillMaxWidth(if (inThread) 0.9f else 0.96f)) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!inThread) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.subtitle2, color = qetaraTeal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(time, style = MaterialTheme.typography.caption, color = qetaraMuted)
                    }
                    entry.peer?.let { Text(it.endpoint(), style = MaterialTheme.typography.caption, color = qetaraMuted) }
                }
                if (body != null) {
                    SelectionContainer { Text(body, style = MaterialTheme.typography.body1, maxLines = 5, overflow = TextOverflow.Ellipsis) }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkspaceIcon(WorkspaceGlyph.FILE, Modifier.size(18.dp), qetaraMuted)
                        Text(entry.fileName, Modifier.weight(1f), style = MaterialTheme.typography.body2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(formatBytes(entry.totalBytes), style = MaterialTheme.typography.caption, color = qetaraMuted)
                    }
                }
                Text(if (inThread) "$time · $status" else status, style = MaterialTheme.typography.caption,
                    color = if (entry.phase == DesktopFlashPhase.FAILED) MaterialTheme.colors.error else qetaraMuted)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    TextButton(onOpen, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(if (body != null) flashCopy("Ver texto", "View text") else flashCopy("Detalles", "Details"))
                    }
                    if (body != null) {
                        TextButton({
                            controller.copyText(entry.id)
                            copied = !controller.state.error
                            copyRevision++
                        }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(when (copied) {
                                true -> flashCopy("Copiado", "Copied")
                                false -> flashCopy("Error", "Failed")
                                null -> flashCopy("Copiar", "Copy")
                            }, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        }
                    } else if (entry.phase == DesktopFlashPhase.COMPLETE && entry.file != null) {
                        TextButton({ controller.showFolder(entry.file) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(flashCopy("Carpeta", "Folder"))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (!entry.outgoing && state.session.active) {
                        TextButton({ if (recipient != null) onChoose(recipient) else onFind() }, enabled = !state.busy,
                            contentPadding = PaddingValues(horizontal = 4.dp)) {
                            Text(if (recipient != null) flashCopy("Responder", "Reply") else flashCopy("Buscar", "Find"))
                        }
                    }
                }
            }
        }
    }
}
