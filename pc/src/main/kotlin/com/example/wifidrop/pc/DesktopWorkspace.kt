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
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.example.wifidrop.protocol.DEFAULT_PORT
import com.example.wifidrop.protocol.MAX_PEER_LABEL_UNITS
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
    val onCopySession: (String?) -> Unit,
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

internal enum class WorkspaceTab(
    private val tabLabel: DesktopText,
    private val tabTitle: DesktopText,
    private val tabDescription: DesktopText,
    val glyph: WorkspaceGlyph
) {
    SHARE(DesktopText("Compartir", "Share"), DesktopText("Compartir archivos", "Share files"), DesktopText("Elige archivos y un equipo de tu red.", "Choose files and a device on your network."), WorkspaceGlyph.SHARE),
    RECEIVE(DesktopText("Recibir", "Receive"), DesktopText("Recibir archivos", "Receive files"), DesktopText("Activa la recepción y comparte tu sesión.", "Start receiving and share your session."), WorkspaceGlyph.RECEIVE),
    CHAT(DesktopText("Mensajes", "Messages"), DesktopText("Mensajes", "Messages"), DesktopText("Conversa con los equipos de tu sesión.", "Chat with devices in your session."), WorkspaceGlyph.CHAT),
    ACTIVITY(DesktopText("Actividad", "Activity"), DesktopText("Actividad", "Activity"), DesktopText("El registro de esta sesión se borra al cerrar Qetara.", "Closing Qetara clears this session’s activity."), WorkspaceGlyph.ACTIVITY),
    SETTINGS(DesktopText("Ajustes", "Settings"), DesktopText("Ajustes", "Settings"), DesktopText("Preferencias de este equipo y conexión local.", "Device preferences and local connection."), WorkspaceGlyph.SETTINGS);

    val label get() = tabLabel.resolve()
    val title get() = tabTitle.resolve()
    val subtitle get() = tabDescription.resolve()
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
            val shortWindow = maxHeight < 560.dp
            Row(Modifier.fillMaxSize()) {
                WorkspaceNavigation(expandedNavigation, shortWindow, selectedTab, state, flashVisible, {
                    selectedTab = it
                    if (flashVisible) actions.onLeaveFlash()
                }, actions.onOpenFlash)
                Box(Modifier.fillMaxHeight().width(1.dp).background(qetaraLine))
                Column(Modifier.weight(1f).fillMaxHeight().padding(if (shortWindow) 12.dp else if (largeText) 16.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(if (shortWindow) 6.dp else if (tightLayout) 12.dp else 20.dp)) {
                    if (flashVisible) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { flashContent() }
                        StatusBadge(
                            receiverStateLabel(state.receiverPhase, separateFromFlash = true),
                            state.receiverPhase == DesktopTaskPhase.RUNNING,
                            error = state.receiverPhase == DesktopTaskPhase.ERROR
                        )
                    } else {
                        WorkspaceHeader(selectedTab, state, shortWindow || (largeText && tightLayout))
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
                                                Text(if (state.credentialsReady) desktopCopy("Activa Recibir para recibir respuestas.", "Turn on receiving to get replies.") else desktopCopy("Completa la sesión para enviar mensajes.", "Set up your session to send messages."),
                                                    Modifier.weight(1f), style = MaterialTheme.typography.body2, color = qetaraInk)
                                                TextButton({ connectionExpanded = true }) {
                                                    Text(if (state.credentialsReady) desktopCopy("Ver conexión", "View connection") else desktopCopy("Configurar sesión", "Set up session"))
                                                }
                                            }
                                            if (connectionExpanded) DesktopActionDialog(
                                                onDismissRequest = { connectionExpanded = false },
                                                title = desktopCopy("Conexión", "Connection"),
                                                text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    ChatConnectionCards(state, actions)
                                                } },
                                                confirmButton = { TextButton({ connectionExpanded = false }) { Text(desktopCopy("Volver al chat", "Back to chat")) } }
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
private fun WorkspaceNavigation(expanded: Boolean, shortWindow: Boolean, selectedTab: WorkspaceTab, state: DesktopWorkspaceState, flashVisible: Boolean, onSelectTab: (WorkspaceTab) -> Unit, onOpenFlash: () -> Unit) {
    val extra = (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1.5f)
    val width = if (expanded) (176 + 94 * extra).dp else (76 + 60 * extra).dp
    val tight = shortWindow || (!expanded && extra > 0.3f)
    Surface(color = qetaraCanvasElevated, modifier = Modifier.width(width).fillMaxHeight()) {
        Column(Modifier.padding(horizontal = if (expanded) 16.dp else 8.dp, vertical = if (shortWindow) 8.dp else if (tight) 12.dp else 24.dp)) {
            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QetaraLogoMark(Modifier.size(if (shortWindow) 40.dp else 48.dp), qetaraInk)
                    Text("Qetara", maxLines = 1, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    QetaraLogoMark(Modifier.size(if (shortWindow) 40.dp else 48.dp), qetaraInk)
                    if (!shortWindow) Text("Qetara", maxLines = 1, style = MaterialTheme.typography.caption, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                }
            }
            Spacer(Modifier.height(if (tight) 8.dp else 24.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (tight) 2.dp else 8.dp)) {
                WorkspaceTab.entries.forEach { tab ->
                    WorkspaceNavigationItem(tab.label, tab.glyph, !flashVisible && selectedTab == tab, expanded, shortWindow, true, if (tab == WorkspaceTab.CHAT) state.unreadMessages else 0) { onSelectTab(tab) }
                }
                Divider(Modifier.padding(vertical = if (shortWindow) 3.dp else 8.dp), color = qetaraLine)
                WorkspaceNavigationItem("Flash", WorkspaceGlyph.FLASH, flashVisible, expanded, shortWindow, !flashVisible, state.flashApprovals, state.flashActive, onOpenFlash)
            }
            if (!shortWindow) {
                Spacer(Modifier.height(16.dp))
                Divider(color = qetaraLine)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(qetaraTeal, RoundedCornerShape(50)))
                    Text(if (expanded) desktopCopy("En tu red local", "On your network") else "Local", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.caption, color = qetaraMuted)
                }
            }
        }
    }
}

@Composable
private fun WorkspaceNavigationItem(label: String, glyph: WorkspaceGlyph, selected: Boolean, expanded: Boolean, shortWindow: Boolean, enabled: Boolean, count: Int = 0, active: Boolean = false, onClick: () -> Unit) {
    val foreground = if (selected) qetaraTeal else if (!enabled) qetaraMuted.copy(alpha = .6f) else qetaraMuted
    Surface(color = if (selected) qetaraMist else Color.Transparent, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().heightIn(min = if (shortWindow || expanded) 48.dp else 56.dp).selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick)) {
        if (expanded) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = if (shortWindow) 6.dp else 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorkspaceIcon(glyph, color = foreground)
                Text(label, Modifier.weight(1f), fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (count > 0) NavigationCount(count)
                else if (active) Box(Modifier.size(6.dp).background(qetaraTeal, RoundedCornerShape(50)))
            }
        } else {
            Column(Modifier.padding(vertical = if (shortWindow) 3.dp else 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                Box {
                    WorkspaceIcon(glyph, Modifier.size(if (shortWindow) 20.dp else 24.dp), color = foreground)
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
            val narrow = maxWidth < 580.dp && LocalDensity.current.fontScale > 1.35f
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (narrow) tab.label else tab.title, fontSize = if (narrow) 16.sp else 20.sp,
                    lineHeight = if (narrow) 22.sp else 26.sp, fontWeight = FontWeight.SemiBold, color = qetaraInk)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    StatusBadge(receiverStateLabel(state.receiverPhase, separateFromFlash = state.flashActive),
                        state.receiverPhase == DesktopTaskPhase.RUNNING, error = state.receiverPhase == DesktopTaskPhase.ERROR)
                }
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
            Text(state.deviceName.ifBlank { desktopCopy("Este equipo", "This device") }, style = MaterialTheme.typography.body2, color = qetaraInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            IconButton(onDismiss, modifier = Modifier.size(44.dp).semantics { contentDescription = desktopCopy("Cerrar aviso", "Dismiss notice") }) { WorkspaceIcon(WorkspaceGlyph.CLOSE, Modifier.size(20.dp), qetaraMuted) }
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
private fun CopySessionButton(state: DesktopWorkspaceState, onCopy: (String?) -> Unit) {
    val choices = remember(state.localEndpoints) { desktopSessionAddressChoices(state.localEndpoints) }
    val primary = desktopConnectionPrimaryEndpoint(choices)
    val needsChoice = choices.size > 1 || (choices.isNotEmpty() && primary == null)
    // A network refresh can remove or reassign a displayed address. Dismiss the prior choice.
    var choosing by remember(choices, state.token, state.pin, state.port) { mutableStateOf(false) }
    TextButton(
        onClick = { if (needsChoice) choosing = true else onCopy(primary?.address) },
        enabled = state.validPort, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
    ) {
        WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(18.dp), qetaraTeal)
        Spacer(Modifier.width(8.dp))
        Text(if (needsChoice) desktopCopy("Copiar sesión…", "Copy session…") else desktopCopy("Copiar sesión", "Copy session"))
    }
    if (!choosing) return
    fun copy(address: String?) {
        choosing = false
        onCopy(address)
    }
    DesktopActionDialog(
        onDismissRequest = { choosing = false }, maxWidth = 510.dp,
        title = desktopCopy("¿Qué IP quieres compartir?", "Which IP should you share?"),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(desktopCopy("Elige la dirección que muestra el otro equipo para este PC. Se copiarán también el puerto, el código y el PIN.",
                    "Choose the address shown for this PC on the other device. This also copies the port, code and PIN."))
                choices.forEach { endpoint ->
                    OutlinedButton({ copy(endpoint.address) }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp)) {
                        WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(18.dp), qetaraTeal)
                        Spacer(Modifier.width(8.dp))
                        Text("${endpoint.label} · ${endpoint.address}")
                    }
                }
            }
        },
        dismissButton = { TextButton({ choosing = false }) { Text(desktopCopy("Cancelar", "Cancel")) } },
        confirmButton = { TextButton({ copy(null) }) { Text(desktopCopy("Copiar sin IP", "Copy without IP")) } }
    )
}

@Composable
private fun SessionCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    val focused = LocalWindowInfo.current.isWindowFocused
    // Reading a PIN is an explicit choice for this session and this window focus only.
    var showPin by remember(state.token, focused) { mutableStateOf(false) }
    WorkspaceCard(desktopCopy("Sesión compartida", "Shared session")) {
        Text(desktopCopy("Usa el mismo código y PIN en los dos equipos.", "Use the same code and PIN on both devices."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        OutlinedTextField(
            state.token, actions.onTokenChange,
            label = { Text(desktopCopy("Código de sesión", "Session code")) },
            placeholder = { Text(desktopCopy("Ej. QETARA24", "E.g. QETARA24")) },
            singleLine = true,
            readOnly = state.settingsLocked,
            isError = state.token.isNotBlank() && !desktopValidToken(state.token),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            state.pin, actions.onPinChange,
            label = { Text(desktopCopy("PIN de 6 dígitos", "6-digit PIN")) },
            singleLine = true,
            readOnly = state.settingsLocked,
            isError = state.pin.isNotBlank() && !desktopValidPin(state.pin),
            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton({ showPin = !showPin }, enabled = focused, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(if (showPin) desktopCopy("Ocultar", "Hide") else desktopCopy("Ver", "Show"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (state.token.isNotBlank() && !desktopValidToken(state.token)) {
            Text(desktopCopy("Usa de 4 a 32 letras A–Z o números.", "Use 4 to 32 letters A–Z or digits."), style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
        } else if (state.pin.isNotBlank() && !desktopValidPin(state.pin)) {
            Text(desktopCopy("El PIN debe tener exactamente 6 dígitos.", "The PIN must have exactly 6 digits."), style = MaterialTheme.typography.caption, color = MaterialTheme.colors.error)
        }
        if (!state.settingsLocked) {
            OutlinedButton({ showPin = false; actions.onCreateSession() }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) {
                Text(if (state.credentialsReady) desktopCopy("Crear otra sesión", "New session") else desktopCopy("Crear sesión", "Create session"))
            }
        }
        if (state.credentialsReady) {
            Text(
                when (state.receiverPhase) {
                    DesktopTaskPhase.RUNNING -> desktopCopy("Recepción activa · ", "Receiving · ") + state.sessionRemaining
                    DesktopTaskPhase.STARTING -> desktopCopy("Activando recepción…", "Starting receiver…")
                    DesktopTaskPhase.STOPPING -> desktopCopy("Deteniendo recepción…", "Stopping receiver…")
                    DesktopTaskPhase.ERROR -> state.receiverStatus
                    DesktopTaskPhase.IDLE -> desktopCopy("Sesión lista. Activa la recepción para recibir aquí.", "Session ready. Turn on receiving here to get files and messages.")
                },
                style = MaterialTheme.typography.body2,
                color = if (state.receiverPhase == DesktopTaskPhase.ERROR) MaterialTheme.colors.error else qetaraTeal
            )
            if (!state.receiverBusy) {
                Button(actions.onStartReceiver, enabled = state.receiverIssues.isEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text(desktopCopy("Activar recepción aquí", "Receive on this device")) }
            }
            CopySessionButton(state, actions.onCopySession)
            if (state.validPort && state.port.toIntOrNull() != DEFAULT_PORT) {
                Text(desktopCopy("Para conectar con Android, usa el puerto $DEFAULT_PORT en Ajustes.",
                    "To connect to Android, use port $DEFAULT_PORT in Settings."),
                    style = MaterialTheme.typography.caption, color = qetaraInk)
            }
        }
        if (state.settingsLocked) {
            Text(desktopCopy("La sesión queda fija mientras hay recepción o envíos activos.", "You can change sessions once sending and receiving have stopped."), style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        Divider(color = qetaraLine)
        Text(desktopCopy("Comparte estos datos solo con la persona destinataria.", "Share these details only with your recipient."), style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
private fun SendCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    var allPeersVisible by remember { mutableStateOf(false) }
    WorkspaceCard(desktopCopy("Archivos para compartir", "Files to share")) {
        DesktopFileDropZone(state.filePath, state.isFileDragActive, actions.onChooseFile, enabled = !state.sendingBusy)
        DesktopSelectedFiles(state.filePaths.map(::File), enabled = !state.sendingBusy, onClear = actions.onClearFiles, onRemove = actions.onRemoveFile, inspection = state.selectedFilesInspection)
        Divider(color = qetaraLine)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 340.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(desktopCopy("Equipo receptor", "Receiving device"), Modifier.weight(1f), style = MaterialTheme.typography.subtitle2, color = qetaraInk)
                    SearchPeersButton(state, actions)
                }
            } else {
                Column {
                    Text(desktopCopy("Equipo receptor", "Receiving device"), style = MaterialTheme.typography.subtitle2, color = qetaraInk)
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
                    Text(desktopCopy("Activa Recibir en el otro equipo o escribe su dirección.", "Turn on receiving on the other device or enter its address."), style = MaterialTheme.typography.caption, color = qetaraMuted)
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
                    Text(if (allPeersVisible) desktopCopy("Mostrar menos equipos", "Show fewer devices") else desktopCopy("Mostrar todos los equipos (${state.peers.size})", "Show all devices (${state.peers.size})"))
                }
            }
        }
        OutlinedTextField(
            state.host, actions.onHostChange,
            label = { Text(desktopCopy("IP o nombre del equipo", "Device IP or name")) },
            placeholder = { Text(desktopCopy("Ej. 192.168.1.25", "E.g. 192.168.1.25")) },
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
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < (350 * LocalDensity.current.fontScale).dp
            val scroll = key(state.sendingPhase, state.host) { rememberScrollState() }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).heightIn(max = if (compact) 122.dp else 100.dp).verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!state.sendingBusy && state.selectedFilesCount > 0 && state.host.isNotBlank() &&
                        desktopDestinationIssue(state.host, state.fileRecipient, state.peers) == null) {
                        val chosen = state.peers.firstOrNull { it.ip == state.host }?.label?.takeIf { it != state.host && it.isNotBlank() }
                        Text((if (compact) "" else desktopCopy("Para ", "To ")) + state.host + (chosen?.let { " · $it" } ?: ""), style = MaterialTheme.typography.subtitle2,
                            color = qetaraInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(feedback.status, style = if (compact) MaterialTheme.typography.caption else MaterialTheme.typography.body2,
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
                        Text(when {
                            state.sendingPhase == DesktopTaskPhase.STOPPING -> desktopCopy("Cancelando…", "Canceling…")
                            compact -> desktopCopy("Cancelar", "Cancel")
                            else -> desktopCopy("Cancelar envío", "Cancel transfer")
                        })
                    }
                } else Button(actions.onSend, enabled = state.sendIssues.isEmpty(),
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.heightIn(min = 48.dp), elevation = ButtonDefaults.elevation(0.dp)) {
                    Text(when {
                        compact && state.sendingPhase == DesktopTaskPhase.ERROR -> desktopCopy("Reintentar", "Retry")
                        compact -> desktopCopy("Enviar", "Send")
                        state.sendingPhase == DesktopTaskPhase.ERROR -> desktopCopy("Volver a intentar", "Try again")
                        state.selectedFilesCount <= 1 -> desktopCopy("Enviar archivo", "Send file")
                        else -> desktopCopy("Enviar ${state.selectedFilesCount} archivos", "Send ${state.selectedFilesCount} files")
                    }, fontWeight = FontWeight.SemiBold)
                }
            }
            if (scroll.maxValue > 0) VerticalScrollbar(rememberScrollbarAdapter(scroll),
                Modifier.align(Alignment.CenterStart).padding(vertical = 10.dp, horizontal = 4.dp).height(if (compact) 122.dp else 100.dp))
        }
    }
}

@Composable
private fun ReceiveCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard(desktopCopy("Recepción en este equipo", "Receive on this device")) {
        Text(
            state.receiverStatus,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.body2,
            color = if (state.receiverPhase == DesktopTaskPhase.ERROR) MaterialTheme.colors.error else qetaraMuted
        )
        state.receivingProgress?.let { LinearProgressIndicator(it, Modifier.fillMaxWidth(), color = qetaraTeal) }
        if (state.receiverPhase == DesktopTaskPhase.RUNNING) {
            StatusBadge(desktopCopy("Sesión activa · ", "Active session · ") + state.sessionRemaining, true)
            val primary = desktopConnectionPrimaryEndpoint(state.localEndpoints)
            if (primary != null) DesktopAddressRow(primary.label, primary.address, state.port)
            else Text(desktopCopy("Sin una dirección de Wi-Fi o Ethernet disponible. Revisa Ajustes → Red local.", "No Wi-Fi or Ethernet address available. Check Settings → Local network."),
                style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
        OutlinedTextField(state.outputDirectory, actions.onOutputDirectoryChange, label = { Text(desktopCopy("Guardar archivos en", "Save files in")) }, singleLine = true, enabled = !state.receiverBusy, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(actions.onChooseDirectory, enabled = !state.receiverBusy, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Elegir carpeta", "Choose folder")) }
            TextButton(actions.onOpenDirectory, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Abrir carpeta", "Open folder")) }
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
                DesktopTaskPhase.STARTING -> desktopCopy("Activando recepción…", "Starting receiver…")
                DesktopTaskPhase.STOPPING -> desktopCopy("Deteniendo…", "Stopping…")
                DesktopTaskPhase.RUNNING -> desktopCopy("Detener recepción", "Stop receiving")
                else -> desktopCopy("Activar recepción", "Start receiving")
            }, fontWeight = FontWeight.SemiBold)
        }
        Text(desktopCopy("Los equipos con tu código y PIN podrán enviarte archivos y mensajes mientras esté activa.", "While receiving is on, devices with your code and PIN can send you files and messages."), style = MaterialTheme.typography.caption, color = qetaraMuted)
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
        WorkspaceCard(desktopCopy("Recibir respuestas", "Receive replies")) {
            Text(desktopCopy("Activa la recepción para que puedan responderte en este equipo.", "Turn on receiving to get replies on this device."), style = MaterialTheme.typography.body2, color = qetaraMuted)
            Button(actions.onStartReceiver, enabled = state.receiverIssues.isEmpty() && !state.receiverBusy, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text(desktopCopy("Activar recepción", "Start receiving")) }
        }
    }
}

@Composable
private fun RecentTransfers(entries: List<DesktopTransferEntry>, actions: DesktopWorkspaceActions) {
    WorkspaceCard(desktopCopy("Archivos recientes", "Recent files")) {
        if (entries.isEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = qetaraCanvas, shape = RoundedCornerShape(12.dp)) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { WorkspaceIcon(WorkspaceGlyph.FOLDER, color = qetaraMuted) }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(desktopCopy("Aún no hay transferencias", "No transfers yet"), style = MaterialTheme.typography.body2, fontWeight = FontWeight.Medium, color = qetaraInk)
                    Text(desktopCopy("Los archivos de esta sesión aparecerán aquí.", "Files from this session will appear here."), style = MaterialTheme.typography.caption, color = qetaraMuted)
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
                        (if (entry.incoming) desktopCopy("De ", "From ") else desktopCopy("A ", "To ")) + entry.peer + " · " + formatBytes(entry.bytes),
                        style = MaterialTheme.typography.caption,
                        color = qetaraMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(entry.timestamp + " · " + entry.outcome, style = MaterialTheme.typography.caption, color = qetaraMuted)
                    entry.path?.let { path ->
                        TextButton({ actions.onOpenReceivedFile(path) }, modifier = Modifier.heightIn(min = 44.dp), contentPadding = PaddingValues(horizontal = 0.dp)) { Text(desktopCopy("Ver en carpeta", "Show in folder")) }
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
    DesktopTaskPhase.STARTING -> if (separateFromFlash) desktopCopy("Activando recepción habitual…", "Starting session receiver…") else desktopCopy("Activando recepción…", "Starting receiver…")
    DesktopTaskPhase.RUNNING -> if (separateFromFlash) desktopCopy("Recepción habitual activa", "Session receiver on") else desktopCopy("Disponible para recibir", "Ready to receive")
    DesktopTaskPhase.STOPPING -> if (separateFromFlash) desktopCopy("Deteniendo recepción habitual…", "Stopping session receiver…") else desktopCopy("Deteniendo recepción…", "Stopping receiver…")
    DesktopTaskPhase.ERROR -> if (separateFromFlash) desktopCopy("Error de recepción habitual", "Session receiver error") else desktopCopy("Error de recepción", "Receiver error")
    DesktopTaskPhase.IDLE -> if (separateFromFlash) desktopCopy("Recepción habitual desactivada", "Session receiver off") else desktopCopy("Recepción desactivada", "Receiving off")
}

@Composable
private fun SearchPeersButton(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    TextButton(actions.onRefreshPeers, enabled = state.discoveryPhase !in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING), modifier = Modifier.heightIn(min = 44.dp)) {
        WorkspaceIcon(WorkspaceGlyph.SEARCH, Modifier.size(18.dp), qetaraTeal)
        Spacer(Modifier.width(6.dp))
        Text(if (state.discoveryPhase in listOf(DesktopTaskPhase.STARTING, DesktopTaskPhase.RUNNING)) desktopCopy("Buscando…", "Searching…") else desktopCopy("Buscar equipos", "Find devices"))
    }
}

@Composable
private fun SettingsCards(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions, wide: Boolean, onShowLicenses: () -> Unit) {
    if (state.settingsLocked) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            WorkspaceIcon(WorkspaceGlyph.LOCK, Modifier.size(18.dp), qetaraTeal)
            Text(desktopCopy("Detén la recepción y termina los envíos para editar los ajustes.", "Stop receiving and finish sending before changing settings."), style = MaterialTheme.typography.body2, color = qetaraMuted)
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
    WorkspaceCard(desktopCopy("Este equipo", "This device")) {
        var editTooLong by remember(state.deviceName, state.settingsLocked) { mutableStateOf(false) }
        OutlinedTextField(state.deviceName, { candidate ->
            editTooLong = candidate.length > MAX_PEER_LABEL_UNITS
            if (!editTooLong) actions.onDeviceNameChange(candidate)
        }, label = { Text(desktopCopy("Nombre visible", "Display name")) },
            isError = editTooLong, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
        if (editTooLong) {
            Text(desktopCopy("El nombre es demasiado largo. Se mantuvo el texto anterior.",
                "That name is too long. Your text is unchanged."), color = MaterialTheme.colors.error,
                style = MaterialTheme.typography.body2, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (state.deviceName.length >= MAX_PEER_LABEL_UNITS - 10 || editTooLong) {
            Text("${state.deviceName.length}/$MAX_PEER_LABEL_UNITS", style = MaterialTheme.typography.caption,
                color = qetaraMuted, modifier = Modifier.align(Alignment.End))
        }
        if (state.flashActive) Text(desktopCopy("Flash usará el nombre nuevo la próxima vez que lo actives.",
            "Flash will use the new name the next time you turn it on."), style = MaterialTheme.typography.caption, color = qetaraMuted)
        Text(desktopCopy("Huella de identidad", "Identity fingerprint"), style = MaterialTheme.typography.subtitle2, color = qetaraInk)
        Surface(color = qetaraCanvas, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            SelectionContainer { Text(state.identityFingerprint, Modifier.padding(12.dp), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.caption, color = qetaraInk) }
        }
        Text(desktopCopy("Compárala con la solicitud de Android antes de aprobar la conexión.", "Compare it with the request on Android before approving the connection."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        TextButton(actions.onCopyFingerprint, modifier = Modifier.heightIn(min = 44.dp)) {
            WorkspaceIcon(WorkspaceGlyph.COPY, Modifier.size(18.dp), qetaraTeal)
            Spacer(Modifier.width(8.dp))
            Text(desktopCopy("Copiar huella", "Copy fingerprint"))
        }
    }
}

@Composable
private fun ConnectionSettingsCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard(desktopCopy("Conexión", "Connection")) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 440.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(state.port, actions.onPortChange, isError = !state.validPort, label = { Text(desktopCopy("Puerto", "Port")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                    OutlinedTextField(state.retries, actions.onRetriesChange, isError = !state.validRetries, label = { Text(desktopCopy("Reintentos (1–10)", "Retries (1–10)")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                    OutlinedTextField(state.sessionMinutes, actions.onSessionMinutesChange, isError = !state.validMinutes, label = { Text(desktopCopy("Sesión (min)", "Session (min)")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(state.port, actions.onPortChange, isError = !state.validPort, label = { Text(desktopCopy("Puerto", "Port")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.retries, actions.onRetriesChange, isError = !state.validRetries, label = { Text(desktopCopy("Reintentos (1–10)", "Retries (1–10)")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(state.sessionMinutes, actions.onSessionMinutesChange, isError = !state.validMinutes, label = { Text(desktopCopy("Sesión (minutos)", "Session (minutes)")) }, singleLine = true, enabled = !state.settingsLocked, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        val settingsIssue = when {
            !state.validPort -> desktopCopy("Escribe un puerto entre 1 y 65535.", "Enter a port from 1 to 65535.")
            !state.validRetries -> desktopCopy("Elige entre 1 y 10 reintentos.", "Choose 1 to 10 retries.")
            !state.validMinutes -> desktopCopy("Elige una duración entre 1 y 1440 minutos.", "Choose a duration from 1 to 1440 minutes.")
            else -> null
        }
        if (settingsIssue != null) Text(settingsIssue, style = MaterialTheme.typography.body2, color = MaterialTheme.colors.error)
        Text(desktopCopy("Usa el mismo puerto en ambos equipos. Android usa el $DEFAULT_PORT. La recepción caduca en 1–1440 minutos.", "Use the same port on both devices. Android uses $DEFAULT_PORT. Receiving expires after 1–1440 minutes."), style = MaterialTheme.typography.caption, color = qetaraMuted)
        Button(actions.onSaveSettings, enabled = !state.settingsLocked && settingsIssue == null, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text(desktopCopy("Guardar preferencias", "Save preferences")) }
        Text(desktopCopy("El código, PIN y mensajes no se guardan en las preferencias.", "Preferences exclude your code, PIN and messages."), style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
internal fun DesktopAddressRow(label: String?, address: String, port: String?) {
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
            Text(copy.resolve(), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun LocalNetworkCard(state: DesktopWorkspaceState, actions: DesktopWorkspaceActions) {
    WorkspaceCard(desktopCopy("Red local", "Local network")) {
        if (state.localEndpoints.isEmpty()) Text(desktopCopy("Sin dirección local. Conéctate a Wi-Fi o Ethernet y actualiza la red.", "No local address. Connect to Wi-Fi or Ethernet and refresh the network."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        state.localEndpoints.forEach { endpoint ->
            DesktopAddressRow(endpoint.label, endpoint.address, null)
        }
        TextButton(actions.onRefreshPeers, enabled = state.discoveryPhase != DesktopTaskPhase.RUNNING, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Actualizar red", "Refresh network")) }
        Text(desktopCopy("El otro equipo debe tener Recibir activo. Si usas una VPN, comprueba si permite acceder a la red local. Las redes de invitados pueden aislar los equipos.", "Turn on receiving on the other device. If you use a VPN, check whether it allows local network access. Guest networks may isolate devices."),
            style = MaterialTheme.typography.caption, color = qetaraMuted)
    }
}

@Composable
private fun AboutCard(actions: DesktopWorkspaceActions, onShowLicenses: () -> Unit) {
    WorkspaceCard(desktopCopy("Acerca de Qetara", "About Qetara")) {
        Text(desktopCopy("Código abierto. Archivos y mensajes directos entre tus equipos.", "Open source. Send files and messages directly between your devices."), style = MaterialTheme.typography.body2, color = qetaraMuted)
        Text(desktopCopy("Cada archivo verifica su integridad antes de confirmar la recepción.", "Qetara checks each file’s integrity before confirming delivery."), style = MaterialTheme.typography.caption, color = qetaraMuted)
        OutlinedButton(onShowLicenses, modifier = Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(8.dp)) { Text(desktopCopy("Licencias de código abierto", "Open-source licenses")) }
        TextButton(actions.onOpenSource, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Desarrollador en GitHub", "Developer on GitHub")) }
    }
}
