package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

internal data class DesktopWorkspaceState(
    val token: String,
    val pin: String,
    val deviceName: String,
    val outputDirectory: String,
    val host: String,
    val filePaths: List<String>,
    val port: String,
    val retries: String,
    val sessionMinutes: String,
    val localEndpoints: List<LocalNetworkEndpoint>,
    val peers: List<DesktopLanPeer>,
    val discoveryPhase: DesktopTaskPhase,
    val discoveryStatus: String,
    val receiverPhase: DesktopTaskPhase,
    val receiverStatus: String,
    val sendingPhase: DesktopTaskPhase,
    val sendingStatus: String,
    val sendingProgress: Float?,
    val receivingProgress: Float?,
    val receiverIssues: List<String>,
    val sendIssues: List<String>,
    val credentialsReady: Boolean,
    val isFileDragActive: Boolean,
    val transfers: List<DesktopTransferEntry>,
    val notice: String?,
    val sessionRemaining: String,
    val unreadMessages: Int = 0,
    val identityFingerprint: String = "",
    val messageSending: Boolean = false,
    val flashActive: Boolean = false,
    val flashApprovals: Int = 0,
    val sendingOutcome: DesktopSendOutcome? = null,
    val selectedFilesInspection: DesktopFilesInspection? = null,
    val fileRecipient: DesktopLanPeer? = null
) {
    val filePath: String get() = filePaths.firstOrNull().orEmpty()
    val selectedFilesCount: Int get() = filePaths.size
    val receiverBusy: Boolean get() = receiverPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)
    val sendingBusy: Boolean get() = sendingPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING, DesktopTaskPhase.STOPPING)
    val settingsLocked: Boolean get() = receiverBusy || sendingBusy || messageSending
    val validPort: Boolean get() = desktopNumber(port, 1..65535) != null
    val validRetries: Boolean get() = desktopNumber(retries, 1..10) != null
    val validMinutes: Boolean get() = desktopNumber(sessionMinutes, 1..1440) != null
}

internal data class DesktopWorkspaceActions(
    val onTokenChange: (String) -> Unit,
    val onPinChange: (String) -> Unit,
    val onDeviceNameChange: (String) -> Unit,
    val onOutputDirectoryChange: (String) -> Unit,
    val onHostChange: (String) -> Unit,
    val onPortChange: (String) -> Unit,
    val onRetriesChange: (String) -> Unit,
    val onSessionMinutesChange: (String) -> Unit,
    val onCreateSession: () -> Unit,
    val onCopySession: () -> Unit,
    val onChooseFile: () -> Unit,
    val onClearFiles: () -> Unit,
    val onChooseDirectory: () -> Unit,
    val onOpenDirectory: () -> Unit,
    val onOpenReceivedFile: (String) -> Unit,
    val onRefreshPeers: () -> Unit,
    val onSelectPeer: (DesktopLanPeer) -> Unit,
    val onStartReceiver: () -> Unit,
    val onStopReceiver: () -> Unit,
    val onSend: () -> Unit,
    val onCancelSend: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onChatVisibilityChange: (Boolean) -> Unit,
    val onSaveSettings: () -> Unit,
    val onOpenSource: () -> Unit,
    val onCopyFingerprint: () -> Unit = {},
    val onOpenFlash: () -> Unit = {},
    val onLeaveFlash: () -> Unit = {},
    val onRemoveFile: (File) -> Unit = {}
)

internal enum class WorkspaceTab(val label: String, val title: String, val subtitle: String, val glyph: WorkspaceGlyph) {
    SHARE("Compartir", "Compartir archivos", "Elige archivos y un equipo de tu red.", WorkspaceGlyph.SHARE),
    RECEIVE("Recibir", "Recibir archivos", "Activa la recepción y comparte tu sesión.", WorkspaceGlyph.RECEIVE),
    CHAT("Mensajes", "Mensajes", "Conversa con los equipos de tu sesión.", WorkspaceGlyph.CHAT),
    ACTIVITY("Actividad", "Actividad", "El registro de esta sesión se borra al cerrar Qetara.", WorkspaceGlyph.ACTIVITY),
    SETTINGS("Ajustes", "Ajustes", "Preferencias de este equipo y conexión local.", WorkspaceGlyph.SETTINGS)
}

@Composable
internal fun DesktopWorkspace(
    state: DesktopWorkspaceState,
    actions: DesktopWorkspaceActions,
    chatContent: @Composable (() -> Unit) -> Unit,
    activityContent: @Composable (Modifier) -> Unit,
    flashVisible: Boolean = false,
    flashContent: @Composable () -> Unit = {},
    initialTab: WorkspaceTab = WorkspaceTab.SHARE,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(initialTab) }
    var showLicenses by remember { mutableStateOf(false) }
    if (showLicenses) DesktopLicensesDialog { showLicenses = false }
    val pageScroll = rememberScrollState()
    LaunchedEffect(selectedTab, flashVisible) {
        actions.onChatVisibilityChange(selectedTab == WorkspaceTab.CHAT && !flashVisible)
        pageScroll.scrollTo(0)
    }
    Surface(color = qetaraCanvas, modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = LocalDensity.current.fontScale
            val largeText = scale > 1.3f
            val expandedNavigation = maxWidth >= (1040 + 80 * (scale - 1).coerceAtLeast(0f)).dp
            val tightLayout = maxHeight < 720.dp || selectedTab == WorkspaceTab.CHAT
            Row(Modifier.fillMaxSize()) {
                WorkspaceNavigation(expandedNavigation, selectedTab, state, flashVisible, {
                    selectedTab = it
                    if (flashVisible) actions.onLeaveFlash()
                }, actions.onOpenFlash)
                Box(Modifier.fillMaxHeight().width(1.dp).background(qetaraLine))
                Column(Modifier.weight(1f).fillMaxHeight().padding(if (largeText) 16.dp else 24.dp), verticalArrangement = Arrangement.spacedBy(if (tightLayout) 12.dp else 20.dp)) {
                    if (flashVisible) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { flashContent() }
                        StatusBadge(
                            receiverStateLabel(state.receiverPhase, separateFromFlash = true),
                            state.receiverPhase == DesktopTaskPhase.RUNNING,
                            error = state.receiverPhase == DesktopTaskPhase.ERROR
                        )
                    } else {
                        WorkspaceHeader(selectedTab, state, largeText && tightLayout)
                        state.notice?.let { WorkspaceNotice(it, actions.onDismissNotice) }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val wide = maxWidth >= if (largeText) 870.dp else 760.dp
                            val scrolling = Modifier.fillMaxSize().verticalScroll(pageScroll).padding(end = 12.dp)
                            when (selectedTab) {
                                WorkspaceTab.SHARE -> Column(scrolling, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    if (wide) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                            Column(Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                SendCard(state, actions)
                                                RecentTransfers(state.transfers.takeLast(3).reversed(), actions)
                                            }
                                            Column(Modifier.weight(1f)) { SessionCard(state, actions) }
                                        }
                                    } else {
                                        if (!state.credentialsReady) SessionCard(state, actions)
                                        SendCard(state, actions)
                                        if (state.credentialsReady) SessionCard(state, actions)
                                        RecentTransfers(state.transfers.takeLast(3).reversed(), actions)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                                WorkspaceTab.RECEIVE -> Column(scrolling, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    if (wide) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                            Column(Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                                ReceiveCard(state, actions)
                                                RecentTransfers(state.transfers.filter { it.incoming }.takeLast(12).reversed(), actions)
                                            }
                                            Column(Modifier.weight(1f)) { SessionCard(state, actions) }
                                        }
                                    } else {
                                        ReceiveCard(state, actions)
                                        SessionCard(state, actions)
                                        RecentTransfers(state.transfers.filter { it.incoming }.takeLast(12).reversed(), actions)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            WorkspaceTab.CHAT -> {
                                val needsConnection = !state.credentialsReady || state.receiverPhase != DesktopTaskPhase.RUNNING
                                val sideBySide = wide && needsConnection
                                var connectionExpanded by remember { mutableStateOf(false) }
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Column(Modifier.weight(if (sideBySide) 1.65f else 1f).fillMaxHeight(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!wide && needsConnection) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(if (state.credentialsReady) "Activa Recibir para recibir respuestas." else "Completa la sesión para enviar mensajes.",
                                                    Modifier.weight(1f), style = MaterialTheme.typography.body2, color = qetaraInk)
                                                TextButton({ connectionExpanded = true }) {
                                                    Text(if (state.credentialsReady) "Ver conexión" else "Configurar sesión")
                                                }
                                            }
                                            if (connectionExpanded) AlertDialog(
                                                onDismissRequest = { connectionExpanded = false },
                                                title = { Text("Conexión") },
                                                text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    ChatConnectionCards(state, actions)
                                                } },
                                                confirmButton = { TextButton({ connectionExpanded = false }) { Text("Volver al chat") } }
                                            )
                                        }
                                        ChatSurface(Modifier.weight(1f)) { chatContent { selectedTab = WorkspaceTab.RECEIVE } }
                                    }
                                    if (sideBySide) {
                                        val connectionScroll = rememberScrollState()
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            Column(Modifier.fillMaxSize().verticalScroll(connectionScroll).padding(end = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)) { ChatConnectionCards(state, actions) }
                                            if (connectionScroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(connectionScroll),
                                                Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                                        }
                                    }
                                }
                            }
                                WorkspaceTab.ACTIVITY -> activityContent(Modifier.fillMaxSize())
                                WorkspaceTab.SETTINGS -> Column(scrolling, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    SettingsCards(state, actions, wide) { showLicenses = true }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                            if (selectedTab != WorkspaceTab.ACTIVITY && selectedTab != WorkspaceTab.CHAT && pageScroll.maxValue > 0) {
                                VerticalScrollbar(rememberScrollbarAdapter(pageScroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                            }
                        }
                        if (selectedTab == WorkspaceTab.SHARE) DesktopSendFooter(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceNavigation(expanded: Boolean, selectedTab: WorkspaceTab, state: DesktopWorkspaceState, flashVisible: Boolean, onSelectTab: (WorkspaceTab) -> Unit, onOpenFlash: () -> Unit) {
    val extra = (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1.5f)
    val width = if (expanded) (176 + 94 * extra).dp else (76 + 60 * extra).dp
    val tight = !expanded && extra > 0.3f
    Surface(color = qetaraCanvasElevated, modifier = Modifier.width(width).fillMaxHeight()) {
        Column(Modifier.padding(horizontal = if (expanded) 16.dp else 8.dp, vertical = if (tight) 12.dp else 24.dp)) {
            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QetaraLogoMark(Modifier.size(48.dp), qetaraInk)
                    Text("Qetara", maxLines = 1, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    QetaraLogoMark(Modifier.size(48.dp), qetaraInk)
                    Text("Qetara", maxLines = 1, style = MaterialTheme.typography.caption, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                }
            }
            Spacer(Modifier.height(if (tight) 8.dp else 24.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (tight) 2.dp else 8.dp)) {
                WorkspaceTab.entries.forEach { tab ->
                    WorkspaceNavigationItem(tab.label, tab.glyph, !flashVisible && selectedTab == tab, expanded, true, if (tab == WorkspaceTab.CHAT) state.unreadMessages else 0) { onSelectTab(tab) }
                }
                Divider(Modifier.padding(vertical = 8.dp), color = qetaraLine)
                WorkspaceNavigationItem("Flash", WorkspaceGlyph.FLASH, flashVisible, expanded, !flashVisible, state.flashApprovals, state.flashActive, onOpenFlash)
            }
            Spacer(Modifier.height(16.dp))
            Divider(color = qetaraLine)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).background(qetaraTeal, RoundedCornerShape(50)))
                Text(if (expanded) "En tu red local" else "Local", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.caption, color = qetaraMuted)
            }
        }
    }
}

@Composable
private fun WorkspaceNavigationItem(label: String, glyph: WorkspaceGlyph, selected: Boolean, expanded: Boolean, enabled: Boolean, count: Int = 0, active: Boolean = false, onClick: () -> Unit) {
    val foreground = if (selected) qetaraTeal else if (!enabled) qetaraMuted.copy(alpha = .6f) else qetaraMuted
    Surface(color = if (selected) qetaraMist else Color.Transparent, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().heightIn(min = if (expanded) 48.dp else 56.dp).selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick)) {
        if (expanded) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkspaceIcon(glyph, color = foreground)
                Text(label, Modifier.weight(1f), fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (count > 0) NavigationCount(count)
                else if (active) Box(Modifier.size(6.dp).background(qetaraTeal, RoundedCornerShape(50)))
            }
        } else {
            Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    WorkspaceIcon(glyph, color = foreground)
                    if (count > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-5).dp)) { NavigationCount(count) }
                    else if (active) Box(Modifier.align(Alignment.TopEnd).offset(x = 5.dp).size(6.dp).background(qetaraTeal, RoundedCornerShape(50)))
                }
                Text(label, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = foreground, maxLines = 1)
            }
        }
    }
}

@Composable
private fun NavigationCount(count: Int) {
    Surface(color = qetaraTeal, shape = RoundedCornerShape(50)) {
        Text(if (count > 99) "99+" else count.toString(), Modifier.padding(horizontal = 5.dp, vertical = 2.dp), fontSize = 10.sp, lineHeight = 12.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun WorkspaceHeader(tab: WorkspaceTab, state: DesktopWorkspaceState, compact: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (compact) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tab.title, Modifier.weight(1f), fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                StatusBadge(receiverStateLabel(state.receiverPhase, separateFromFlash = state.flashActive),
                    state.receiverPhase == DesktopTaskPhase.RUNNING, error = state.receiverPhase == DesktopTaskPhase.ERROR)
            }
        } else if (maxWidth >= 620.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { PageHeading(tab.title, tab.subtitle) }
                WorkspaceDeviceStatus(state, Modifier.widthIn(max = 224.dp))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PageHeading(tab.title, tab.subtitle)
                WorkspaceDeviceStatus(state, Modifier.widthIn(max = 280.dp))
            }
        }
    }
}

@Composable
private fun WorkspaceDeviceStatus(state: DesktopWorkspaceState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WorkspaceIcon(WorkspaceGlyph.DEVICES, Modifier.size(18.dp), qetaraMuted)
            Text(state.deviceName.ifBlank { "Este equipo" }, style = MaterialTheme.typography.body2, color = qetaraInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        StatusBadge(
            receiverStateLabel(state.receiverPhase, separateFromFlash = state.flashActive),
            state.receiverPhase == DesktopTaskPhase.RUNNING,
            error = state.receiverPhase == DesktopTaskPhase.ERROR
        )
    }
}

@Composable
private fun WorkspaceNotice(notice: String, onDismiss: () -> Unit) {
    Surface(color = qetaraMist, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, qetaraLine), modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            WorkspaceIcon(WorkspaceGlyph.INFO, color = qetaraTeal)
            Text(notice, Modifier.weight(1f), style = MaterialTheme.typography.body2, color = qetaraInk)
            IconButton(onDismiss, modifier = Modifier.size(44.dp).semantics { contentDescription = "Cerrar aviso" }) { WorkspaceIcon(WorkspaceGlyph.CLOSE, Modifier.size(20.dp), qetaraMuted) }
        }
    }
}

@Composable
private fun PageHeading(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = qetaraInk)
        Text(description, style = MaterialTheme.typography.body2, color = qetaraMuted)
    }
}

@Composable
private fun WorkspaceCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = qetaraCanvasElevated, border = BorderStroke(1.dp, qetaraLine)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, style = MaterialTheme.typography.subtitle1, fontWeight = FontWeight.SemiBold, color = qetaraInk)
            content()
        }
    }
}

@Composable
private fun SessionCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    var showPin by remember { mutableStateOf(false) }
    WorkspaceCard("Sesión compartida") {
        Text("Usa el mismo código y PIN en los dos equipos.", style = MaterialTheme.typography.body2, color = qetaraMuted)
        OutlinedTextField(
            state.token, actions.onTokenChange,
            label = { Text("Código de sesión") },
            placeholder = { Text("Ej. QETARA24") },
            singleLine = true,
            enabled = !state.settingsLocked,
            isError = state.token.isNotBlank() && !desktopValidToken(state.token),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            state.pin, actions.onPinChange,
            label = { Text("PIN de 6 dígitos") },
            singleLine = true,
            enabled = !state.settingsLocked,
            isError = state.pin.isNotBlank() && !desktopValidPin(state.pin),
            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton({ showPin = !showPin }, modifier = Modifier.heightIn(min = 44.dp)) { Text(if (showPin) "Ocultar" else "Ver") } },
            modifier = Modifier.fillMaxWidth()
        )
        if (state.token.isNotBlank() && !desktopValidToken(state.token)) {
            Text("Usa de 4 a 32 letras A–Z o números.", style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
        } else if (state.pin.isNotBlank() && !desktopValidPin(state.pin)) {
            Text("El PIN debe tener exactamente 6 dígitos.", style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
        }
        if (!state.settingsLocked) {
            OutlinedButton(actions.onCreateSession, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) {
                Text(if (state.credentialsReady) "Crear otra sesión" else "Crear sesión")
            }
        }
        if (state.credentialsReady) {
            Text(
                when (state.receiverPhase) {
                    DesktopTaskPhase.RUNNING -> "Recepción activa · " + state.sessionRemaining
                    DesktopTaskPhase.STARTING -> "Activando recepción…"
                    DesktopTaskPhase.STOPPING -> "Deteniendo recepción…"
                    DesktopTaskPhase.ERROR -> state.receiverStatus
                    DesktopTaskPhase.IDLE -> "Sesión lista. Activa la recepción para recibir aquí."
                },
                style = MaterialTheme.typography.body2,
                color = if (state.receiverPhase == DesktopTaskPhase.ERROR) MaterialTheme.colors.error else qetaraTeal
            )
            if (!state.receiverBusy) {
                Button(actions.onStartReceiver, enabled = state.receiverIssues.isEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text("Activar recepción aquí") }
            }
            TextButton(actions.onCopySession, enabled = state.validPort, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(18.dp), qetaraTeal)
                Spacer(Modifier.width(8.dp))
                Text("Copiar sesión")
            }
        }
        if (state.settingsLocked) {
            Text("La sesión queda fija mientras hay recepción o envíos activos.", style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        Divider(color = qetaraLine)
        Text("Comparte estos datos solo con la persona destinataria.", style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
private fun SendCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    var allPeersVisible by remember { mutableStateOf(false) }
    WorkspaceCard("Archivos para compartir") {
        DesktopFileDropZone(state.filePath, state.isFileDragActive, actions.onChooseFile, enabled = !state.sendingBusy)
        DesktopSelectedFiles(state.filePaths.map(::File), enabled = !state.sendingBusy, onClear = actions.onClearFiles, onRemove = actions.onRemoveFile, inspection = state.selectedFilesInspection)
        Divider(color = qetaraLine)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 340.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Equipo receptor", Modifier.weight(1f), style = MaterialTheme.typography.subtitle2, color = qetaraInk)
                    SearchPeersButton(state, actions)
                }
            } else {
                Column {
                    Text("Equipo receptor", style = MaterialTheme.typography.subtitle2, color = qetaraInk)
                    SearchPeersButton(state, actions)
                }
            }
        }
        if (state.discoveryPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING)) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = qetaraTeal)
        }
        if (state.peers.isEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                WorkspaceIcon(WorkspaceGlyph.DEVICES, color = qetaraMuted)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(state.discoveryStatus, style = MaterialTheme.typography.body2, color = qetaraMuted)
                    Text("Activa Recibir en el otro equipo o escribe su dirección.", style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
            }
        } else {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                desktopVisiblePeers(state.peers, state.host, allPeersVisible).forEach { peer ->
                    val selected = state.host == peer.ip && (state.fileRecipient == null || state.fileRecipient.id == peer.id)
                    DesktopLanPeerRow(peer, selected, { actions.onSelectPeer(peer) }, enabled = !state.sendingBusy && peer.sessionActive)
                }
            }
            if (state.peers.size > 8) {
                TextButton({ allPeersVisible = !allPeersVisible }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(if (allPeersVisible) "Mostrar menos equipos" else "Mostrar todos los equipos (${state.peers.size})")
                }
            }
        }
        OutlinedTextField(
            state.host, actions.onHostChange,
            label = { Text("IP o nombre del equipo") },
            placeholder = { Text("Ej. 192.168.1.25") },
            singleLine = true, enabled = !state.sendingBusy,
            modifier = Modifier.fillMaxWidth()
        )
        if (state.fileRecipient != null) {
            desktopDestinationIssue(state.host, state.fileRecipient, state.peers)?.let {
                Text(it, style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
            }
        }
    }
}

@Composable
private fun DesktopSendFooter(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    val feedback = desktopSendFeedback(state.sendingPhase, state.sendingStatus, state.sendIssues, state.sendingOutcome)
    Surface(color = qetaraCanvasElevated, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, qetaraLine)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).heightIn(max = 100.dp).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!state.sendingBusy && state.selectedFilesCount > 0 && state.host.isNotBlank() &&
                    desktopDestinationIssue(state.host, state.fileRecipient, state.peers) == null) {
                    val chosen = state.peers.firstOrNull { it.ip == state.host }?.label?.takeIf { it != state.host && it.isNotBlank() }
                    Text("Para " + state.host + (chosen?.let { " · $it" } ?: ""), style = MaterialTheme.typography.subtitle2,
                        color = qetaraInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(feedback.status, style = MaterialTheme.typography.body2,
                    color = if (state.sendingPhase == DesktopTaskPhase.ERROR) MaterialTheme.colors.error else qetaraMuted)
                feedback.nextIssue?.let { Text(it, style = MaterialTheme.typography.caption, color = qetaraMuted) }
                if (state.sendingBusy) {
                    state.sendingProgress?.let { LinearProgressIndicator(it, Modifier.fillMaxWidth(), color = qetaraTeal) }
                        ?: LinearProgressIndicator(Modifier.fillMaxWidth(), color = qetaraTeal)
                }
            }
            if (state.sendingBusy) {
                OutlinedButton(actions.onCancelSend, enabled = state.sendingPhase != DesktopTaskPhase.STOPPING,
                    modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(8.dp)) {
                    Text(if (state.sendingPhase == DesktopTaskPhase.STOPPING) "Cancelando…" else "Cancelar envío")
                }
            } else Button(actions.onSend, enabled = state.sendIssues.isEmpty(),
                shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 48.dp), elevation = ButtonDefaults.elevation(0.dp)) {
                Text(when {
                    state.sendingPhase == DesktopTaskPhase.ERROR -> "Volver a intentar"
                    state.selectedFilesCount <= 1 -> "Enviar archivo"
                    else -> "Enviar ${state.selectedFilesCount} archivos"
                }, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ReceiveCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard("Recepción en este equipo") {
        Text(
            state.receiverStatus,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.body2,
            color = if (state.receiverPhase == DesktopTaskPhase.ERROR) MaterialTheme.colors.error else qetaraMuted
        )
        state.receivingProgress?.let { LinearProgressIndicator(it, Modifier.fillMaxWidth(), color = qetaraTeal) }
        if (state.receiverPhase == DesktopTaskPhase.RUNNING) {
            StatusBadge("Sesión activa · " + state.sessionRemaining, true)
            val primary = desktopConnectionPrimaryEndpoint(state.localEndpoints)
            if (primary != null) DesktopAddressRow(primary.label, primary.address, state.port)
            else Text("Sin una dirección de Wi-Fi o Ethernet disponible. Revisa Ajustes → Red local.",
                style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        OutlinedTextField(state.outputDirectory, actions.onOutputDirectoryChange, label = { Text("Guardar archivos en") }, singleLine = true, enabled = !state.receiverBusy, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(actions.onChooseDirectory, enabled = !state.receiverBusy, modifier = Modifier.heightIn(min = 44.dp)) { Text("Elegir carpeta") }
            TextButton(actions.onOpenDirectory, modifier = Modifier.heightIn(min = 44.dp)) { Text("Abrir carpeta") }
        }
        if (!state.receiverBusy && state.receiverIssues.isNotEmpty()) {
            Text(state.receiverIssues.first(), style = MaterialTheme.typography.body2, color = qetaraMuted)
        }
        Button(
            if (state.receiverBusy) actions.onStopReceiver else actions.onStartReceiver,
            enabled = if (state.receiverBusy) state.receiverPhase == DesktopTaskPhase.RUNNING else state.receiverIssues.isEmpty(),
            colors = ButtonDefaults.buttonColors(backgroundColor = if (state.receiverBusy) qetaraInk else qetaraTeal, contentColor = Color.White),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(when (state.receiverPhase) {
                DesktopTaskPhase.STARTING -> "Activando recepción…"
                DesktopTaskPhase.STOPPING -> "Deteniendo…"
                DesktopTaskPhase.RUNNING -> "Detener recepción"
                else -> "Activar recepción"
            }, fontWeight = FontWeight.SemiBold)
        }
        Text("Los equipos con tu código y PIN podrán enviarte archivos y mensajes mientras esté activa.", style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
private fun ChatSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(color = qetaraCanvasElevated, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, qetaraLine), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun ChatConnectionCards(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    if (!state.credentialsReady) SessionCard(state, actions)
    if (state.credentialsReady && state.receiverPhase != DesktopTaskPhase.RUNNING) {
        WorkspaceCard("Recibir respuestas") {
            Text("Activa la recepción para que puedan responderte en este equipo.", style = MaterialTheme.typography.body2, color = qetaraMuted)
            Button(actions.onStartReceiver, enabled = state.receiverIssues.isEmpty() && !state.receiverBusy, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text("Activar recepción") }
        }
    }
}

@Composable
private fun RecentTransfers(entries: List<DesktopTransferEntry>, actions: DesktopWorkspaceActions) {
    WorkspaceCard("Archivos recientes") {
        if (entries.isEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = qetaraCanvas, shape = RoundedCornerShape(12.dp)) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { WorkspaceIcon(WorkspaceGlyph.FOLDER, color = qetaraMuted) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Aún no hay transferencias", style = MaterialTheme.typography.body2, fontWeight = FontWeight.Medium, color = qetaraInk)
                    Text("Los archivos de esta sesión aparecerán aquí.", style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
            }
        }
        entries.forEachIndexed { index, entry ->
            if (index > 0) Divider(color = qetaraLine)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(color = qetaraCanvas, shape = RoundedCornerShape(8.dp)) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) { WorkspaceIcon(if (entry.incoming) WorkspaceGlyph.RECEIVE else WorkspaceGlyph.SHARE, Modifier.size(20.dp), qetaraTeal) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(entry.fileName, style = MaterialTheme.typography.body2, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = qetaraInk)
                    Text(
                        (if (entry.incoming) "De " else "A ") + entry.peer + " · " + formatBytes(entry.bytes),
                        style = MaterialTheme.typography.caption,
                        color = qetaraMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(entry.timestamp + " · " + entry.outcome, style = MaterialTheme.typography.caption, color = qetaraMuted)
                    entry.path?.let { path ->
                        TextButton({ actions.onOpenReceivedFile(path) }, modifier = Modifier.heightIn(min = 44.dp), contentPadding = PaddingValues(horizontal = 0.dp)) { Text("Ver en carpeta") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(label: String, active: Boolean, error: Boolean = false) {
    val foreground = if (error) MaterialTheme.colors.error else if (active) qetaraTeal else qetaraMuted
    Surface(shape = RoundedCornerShape(50), color = if (active) qetaraMist else qetaraCanvas, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(foreground, RoundedCornerShape(50)))
            Text(label, style = MaterialTheme.typography.caption, fontWeight = FontWeight.Medium, color = foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun receiverStateLabel(phase: DesktopTaskPhase, separateFromFlash: Boolean): String = when (phase) {
    DesktopTaskPhase.STARTING -> if (separateFromFlash) "Activando recepción habitual…" else "Activando recepción…"
    DesktopTaskPhase.RUNNING -> if (separateFromFlash) "Recepción habitual activa" else "Disponible para recibir"
    DesktopTaskPhase.STOPPING -> if (separateFromFlash) "Deteniendo recepción habitual…" else "Deteniendo recepción…"
    DesktopTaskPhase.ERROR -> if (separateFromFlash) "Error de recepción habitual" else "Error de recepción"
    DesktopTaskPhase.IDLE -> if (separateFromFlash) "Recepción habitual desactivada" else "Recepción desactivada"
}

@Composable
private fun SearchPeersButton(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    TextButton(actions.onRefreshPeers, enabled = state.discoveryPhase !in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING), modifier = Modifier.heightIn(min = 44.dp)) {
        WorkspaceIcon(WorkspaceGlyph.SEARCH, Modifier.size(18.dp), qetaraTeal)
        Spacer(Modifier.width(6.dp))
        Text(if (state.discoveryPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING)) "Buscando…" else "Buscar equipos")
    }
}

@Composable
private fun SettingsCards(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions, wide: Boolean, onShowLicenses: () -> Unit) {
    if (state.settingsLocked) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            WorkspaceIcon(WorkspaceGlyph.LOCK, Modifier.size(18.dp), qetaraTeal)
            Text("Detén la recepción y termina los envíos para editar los ajustes.", style = MaterialTheme.typography.body2, color = qetaraMuted)
        }
    }
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                DeviceSettingsCard(state, actions)
                LocalNetworkCard(state, actions)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ConnectionSettingsCard(state, actions)
                AboutCard(actions, onShowLicenses)
            }
        }
    } else {
        DeviceSettingsCard(state, actions)
        ConnectionSettingsCard(state, actions)
        LocalNetworkCard(state, actions)
        AboutCard(actions, onShowLicenses)
    }
}

@Composable
private fun DeviceSettingsCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard("Este equipo") {
        OutlinedTextField(state.deviceName, actions.onDeviceNameChange, label = { Text("Nombre visible") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
        Text("Huella de identidad", style = MaterialTheme.typography.subtitle2, color = qetaraInk)
        Surface(color = qetaraCanvas, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            SelectionContainer { Text(state.identityFingerprint, Modifier.padding(12.dp), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.caption, color = qetaraInk) }
        }
        Text("Compárala con la solicitud de Android antes de aprobar la conexión.", style = MaterialTheme.typography.body2, color = qetaraMuted)
        TextButton(actions.onCopyFingerprint, modifier = Modifier.heightIn(min = 44.dp)) {
            WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(18.dp), qetaraTeal)
            Spacer(Modifier.width(8.dp))
            Text("Copiar huella")
        }
    }
}

@Composable
private fun ConnectionSettingsCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard("Conexión") {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 440.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(state.port, actions.onPortChange, isError = !state.validPort, label = { Text("Puerto") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                    OutlinedTextField(state.retries, actions.onRetriesChange, isError = !state.validRetries, label = { Text("Reintentos (1–10)") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                    OutlinedTextField(state.sessionMinutes, actions.onSessionMinutesChange, isError = !state.validMinutes, label = { Text("Sesión (min)") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(state.port, actions.onPortChange, isError = !state.validPort, label = { Text("Puerto") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.retries, actions.onRetriesChange, isError = !state.validRetries, label = { Text("Reintentos (1–10)") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.sessionMinutes, actions.onSessionMinutesChange, isError = !state.validMinutes, label = { Text("Sesión (minutos)") }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        val settingsIssue = when {
            !state.validPort -> "Escribe un puerto entre 1 y 65535."
            !state.validRetries -> "Elige entre 1 y 10 reintentos."
            !state.validMinutes -> "Elige una duración entre 1 y 1440 minutos."
            else -> null
        }
        if (settingsIssue != null) Text(settingsIssue, style = MaterialTheme.typography.body2, color = MaterialTheme.colors.error)
        Text("Usa el mismo puerto en ambos equipos. La recepción caduca en 1–1440 minutos.", style = MaterialTheme.typography.caption, color = qetaraMuted)
        Button(actions.onSaveSettings, enabled = !state.settingsLocked && settingsIssue == null, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text("Guardar preferencias") }
        Text("El código, PIN y mensajes no se guardan en las preferencias.", style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
internal fun DesktopAddressRow(label: String?, address: String, port: String?, flash: Boolean = false) {
    var copied by remember(address) { mutableStateOf<Boolean?>(null) }
    var action by remember(address) { mutableIntStateOf(0) }
    LaunchedEffect(action) { if (copied != null) { kotlinx.coroutines.delay(3_000); copied = null } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (label != null) Text(label, style = MaterialTheme.typography.caption, color = qetaraMuted)
            SelectionContainer { Text(if (port == null) address else "$address:$port",
                fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.body2, color = qetaraInk) }
        }
        TextButton({
            copied = runCatching { copyToClipboard(address) }.isSuccess
            action++
        }) {
            val copy = when (copied) {
                true -> flashText("IP copiada", "IP copied")
                false -> flashText("Error al copiar", "Copy failed")
                null -> flashText("Copiar IP", "Copy IP")
            }
            Text(if (flash) copy.resolve() else copy.spanish, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun LocalNetworkCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard("Red local") {
        if (state.localEndpoints.isEmpty()) Text("Sin dirección local. Conéctate a Wi-Fi o Ethernet y actualiza la red.", style = MaterialTheme.typography.body2, color = qetaraMuted)
        state.localEndpoints.forEach { endpoint ->
            DesktopAddressRow(endpoint.label, endpoint.address, null)
        }
        TextButton(actions.onRefreshPeers, enabled = state.discoveryPhase != DesktopTaskPhase.RUNNING, modifier = Modifier.heightIn(min = 44.dp)) { Text("Actualizar red") }
        Text("El otro equipo debe tener Recibir activo. Si usas una VPN, comprueba si permite acceder a la red local. Las redes de invitados pueden aislar los equipos.",
            style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
private fun AboutCard(actions: DesktopWorkspaceActions, onShowLicenses: () -> Unit) {
    WorkspaceCard("Acerca de Qetara") {
        Text("Código abierto. Archivos y mensajes directos entre tus equipos.", style = MaterialTheme.typography.body2, color = qetaraMuted)
        Text("Cada archivo verifica su integridad antes de confirmar la recepción.", style = MaterialTheme.typography.caption, color = qetaraMuted)
        OutlinedButton(onShowLicenses, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text("Licencias de código abierto") }
        TextButton(actions.onOpenSource, modifier = Modifier.heightIn(min = 44.dp)) { Text("Desarrollador en GitHub") }
    }
}
