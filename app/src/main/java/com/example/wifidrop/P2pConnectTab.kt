package com.example.wifidrop

import android.net.wifi.p2p.WifiP2pDevice
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton as MaterialFilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifidrop.presentation.isSessionSyncFailure
import com.example.wifidrop.presentation.isSessionSyncManualPairingRequired
import kotlinx.coroutines.launch

/** The everyday connection flow. Detailed transport controls remain in the advanced view. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun P2pConnectTab(
    state: P2pScreenState,
    onModeChange: (ConnectionMode) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onStartHost: () -> Unit,
    onStartClient: () -> Unit,
    onCancelConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onConnectToPeer: (String) -> Unit,
    onScan: () -> Unit,
    onCancelScan: () -> Unit,
    onUsePeer: (String) -> Unit,
    onSyncSession: () -> Unit,
    onConfirmManualSession: () -> Boolean,
    onDiscardSessionChanges: () -> Unit,
    onRenewSession: () -> Unit,
    onTokenChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onCopyToken: () -> Unit,
    onPasteToken: () -> Unit,
    onOpenSend: () -> Unit,
    onOpenChat: () -> Unit,
    onSaveFavorite: (String) -> Unit,
    onSkipFavorite: (String) -> Unit,
    onTrustPeer: (PendingTrustRequest) -> Unit,
    onRequestForgetPeer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var showManualAddress by rememberSaveable { mutableStateOf(false) }
    val selectPeer: (String) -> Unit = { ip ->
        focusManager.clearFocus()
        showManualAddress = false
        onUsePeer(canonicalPeerAddress(ip) ?: ip)
        scope.launch { listState.animateScrollToItem(2) }
    }
    val direct = state.activeConnectionMode == ConnectionMode.WIFI_DIRECT
    val linked = state.connection?.groupFormed == true
    val host = state.connection?.isGroupOwner == true
    val ready = state.sessionEnabled && (if (direct) !state.directTargetIp.isNullOrBlank() else state.lanConnected && !state.resolvedTargetIp.isNullOrBlank())
    val noReply = !direct && ready && state.resolvedTargetIp in state.lanUnansweredIps
    val exchangeReady = ready && state.sessionReady && !noReply
    val selectedLabel = if (direct) state.directTargetLabel ?: state.directTargetIp else state.resolvedTargetLabel ?: state.resolvedTargetIp
    var manualAddressDraft by rememberSaveable(state.targetIp) { mutableStateOf(state.targetIp) }
    var showCredentials by rememberSaveable { mutableStateOf(false) }
    var showConnectionHelp by rememberSaveable { mutableStateOf(false) }
    var showRememberedPeers by rememberSaveable { mutableStateOf(false) }
    val manualPairing = isSessionSyncManualPairingRequired(state.tokenSyncStatus)
    val waitingForApproval = com.example.wifidrop.presentation.isSessionSyncApprovalRequired(state.tokenSyncStatus)
    val sessionProblem = state.sessionExpired || manualPairing || waitingForApproval ||
        isSessionSyncFailure(state.tokenSyncStatus)
    val sessionSyncing = state.sessionSyncing
    val validCredentials = FileTransfer.isValidToken(state.authToken) && TransferSecurity.isValidPin(state.sessionPin)
    val ownAddress = state.isLocalAddress(manualAddressDraft)
    val invalidAddress = manualAddressDraft.isNotBlank() && (ownAddress || !isValidManualConnectionAddress(manualAddressDraft))
    val canChoosePeer = state.canChoosePeer
    val peers = state.knownServicePeers.filter { com.example.wifidrop.presentation.isAutomaticConnectionAddress(it.ip, state.lanLocalIp) }
        .distinctBy { it.ip }.sortedWith(compareByDescending<KnownPeerSnapshot> { it.trusted }.thenBy { it.label })

    val showSessionSection = state.sessionEnabled && (ready || linked || (state.lanConnected && !direct) || sessionProblem)
    val lanPeersSectionIndex = 3 + if (showSessionSection) 1 else 0
    val manualAddressIndex = lanPeersSectionIndex + 1 + peers.size + if (peers.isEmpty() && !state.lanScanning && !ready) 1 else 0

    LaunchedEffect(manualPairing) {
        if (manualPairing) {
            showCredentials = true
            listState.animateScrollToItem(3)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item("connect-intro") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.conn_connect_devices),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    if (noReply) stringResource(R.string.conn_check_other_device)
                    else if (manualPairing) stringResource(R.string.conn_enter_receiver_credentials)
                    else if (exchangeReady && !sessionProblem && !sessionSyncing) stringResource(R.string.conn_ready_files_messages)
                    else if (direct) stringResource(R.string.conn_nearby_android_no_router)
                    else stringResource(R.string.conn_android_pc_same_wifi),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = !direct,
                        onClick = { onModeChange(ConnectionMode.LAN) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = qetaraFilterChipColors(),
                        leadingIcon = { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text(stringResource(R.string.conn_same_wifi)) }
                    )
                    FilterChip(
                        selected = direct,
                        onClick = { onModeChange(ConnectionMode.WIFI_DIRECT) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = qetaraFilterChipColors(),
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text(stringResource(R.string.conn_wifi_direct)) }
                    )
                }
            }
        }
        item("this-device") {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
                        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stringResource(R.string.conn_this_device), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(state.thisDeviceName.ifBlank { stringResource(R.string.conn_my_android) }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (!direct && state.lanConnected) {
                            Text(state.lanLocalIp ?: stringResource(R.string.conn_connected_network), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item("connection-action") {
            ConnectionStepSurface(active = state.sessionEnabled && !noReply) {
                if (state.sessionEnabled && direct && isDirectActionFailure(state.statusMessage)) {
                    DirectActionFailure(state.statusMessage)
                }
                when {
                    !state.sessionEnabled -> {
                        Text(stringResource(R.string.conn_session_disabled), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_activate_session_hint))
                    }
                    direct && !state.permissionGranted -> {
                        Text(stringResource(R.string.conn_allow_discovery), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_nearby_permission_hint))
                        Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_allow_nearby_connection)) }
                        TextButton(onClick = { onModeChange(ConnectionMode.LAN) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.session_connect_pc))
                        }
                    }
                    direct && !state.p2pEnabled -> {
                        Text(stringResource(R.string.conn_enable_wifi), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_enable_wifi_hint))
                        Button(onClick = onOpenWifiSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_open_wifi_settings)) }
                    }
                    ready -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (noReply) Icons.Rounded.Devices else Icons.Rounded.CheckCircleOutline,
                                contentDescription = null, modifier = Modifier.size(20.dp))
                            Text(stringResource(if (noReply) R.string.conn_previous_device else R.string.conn_selected_device),
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Text(selectedLabel ?: stringResource(R.string.conn_your_other_device), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        when {
                            sessionSyncing -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(stringResource(R.string.conn_preparing_approval_hint))
                            }
                            state.sessionExpired -> {
                                Text(stringResource(R.string.conn_renew_continue))
                                Button(onClick = onRenewSession, enabled = !state.transferBusy) {
                                    Text(stringResource(R.string.conn_renew_session))
                                }
                            }
                            noReply -> {
                                Text(stringResource(if (state.lanScanning) R.string.conn_searching_network
                                    else R.string.conn_scan_no_reply), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                if (state.vpnActive) Text(stringResource(R.string.lan_vpn_help), style = MaterialTheme.typography.bodyMedium)
                                if (state.lanScanning) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Button(onClick = if (state.lanScanning) onCancelScan else onScan) {
                                    Text(stringResource(if (state.lanScanning) R.string.conn_stop_search else R.string.conn_search_again))
                                }
                            }
                            manualPairing -> {
                                Text(stringResource(R.string.conn_enter_credentials_below))
                                FilledTonalButton(onClick = { showCredentials = true; scope.launch { listState.animateScrollToItem(3) } }) { Text(stringResource(R.string.conn_enter_code_pin)) }
                            }
                            !state.sessionReady || sessionProblem || !validCredentials -> {
                                Text(if (waitingForApproval) state.tokenSyncStatus else stringResource(R.string.conn_session_unconfirmed_hint),
                                    style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = onSyncSession, enabled = canChoosePeer) { Text(stringResource(R.string.conn_retry_connection)) }
                                TextButton(onClick = { showCredentials = true; scope.launch { listState.animateScrollToItem(3) } }) { Text(stringResource(R.string.conn_enter_code_pin)) }
                            }
                            else -> {
                                Text(stringResource(R.string.conn_session_confirmed_hint), style = MaterialTheme.typography.bodyMedium)
                                Button(onClick = onOpenSend, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.conn_send_files), Modifier.padding(start = 8.dp))
                                }
                                FilledTonalButton(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.conn_open_chat), Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                        if (direct && linked) {
                            TextButton(onClick = onDisconnect) { Text(stringResource(R.string.conn_disconnect_device)) }
                        }
                    }
                    direct && (state.directCreatingGroup || (linked && host)) -> {
                        Text(if (linked) stringResource(R.string.conn_link_available) else stringResource(R.string.conn_creating_link), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        if (!linked) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        if (linked && state.chatDirectAvailablePeers.isNotEmpty()) {
                            Text(stringResource(R.string.conn_choose_recipient_hint))
                            FilledTonalButton(onClick = onOpenChat) { Text(stringResource(R.string.conn_choose_device)) }
                        } else {
                            Text(stringResource(R.string.conn_other_android_find_hint))
                        }
                        Text(state.thisDeviceName.ifBlank { stringResource(R.string.conn_this_device) }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        OutlinedButton(onClick = if (linked) onDisconnect else onCancelConnect) { Text(stringResource(R.string.conn_close_link)) }
                    }
                    direct && state.directConnecting -> {
                        Text(stringResource(R.string.conn_connecting_devices), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.conn_accept_android_hint))
                        TextButton(onClick = onCancelConnect) { Text(stringResource(R.string.conn_cancel_connection)) }
                    }
                    direct && linked -> {
                        Text(stringResource(R.string.conn_preparing_session), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.conn_approve_host_hint))
                        OutlinedButton(onClick = onSyncSession, enabled = canChoosePeer) { Text(stringResource(R.string.conn_sync_session)) }
                        TextButton(onClick = onDisconnect) { Text(stringResource(R.string.conn_disconnect)) }
                    }
                    direct && state.directDiscovering -> {
                        Text(stringResource(R.string.conn_searching_nearby), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(if (state.peers.isEmpty()) stringResource(R.string.conn_other_android_create_hint)
                            else stringResource(R.string.conn_choose_link_device_below))
                        TextButton(onClick = onCancelConnect) { Text(stringResource(R.string.conn_stop_search)) }
                    }
                    direct -> {
                        Text(stringResource(R.string.conn_connect_wifi_direct), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_create_search_hint))
                        Button(onClick = onStartHost, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_create_a_link)) }
                        OutlinedButton(onClick = onStartClient, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_find_a_device)) }
                    }
                    !state.lanConnected -> {
                        Text(stringResource(R.string.conn_connect_same_wifi), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_other_android_pc_hint))
                        if (state.vpnActive) Text(stringResource(R.string.lan_vpn_help), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onOpenWifiSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_open_wifi_settings)) }
                    }
                    else -> {
                        Text(if (state.lanScanning) stringResource(R.string.conn_searching_network) else stringResource(R.string.conn_find_other_device), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                        Text(stringResource(R.string.conn_pc_receive_hint))
                        if (state.lanScanning) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Button(onClick = if (state.lanScanning) onCancelScan else onScan, modifier = Modifier.fillMaxWidth()) {
                            Text(if (state.lanScanning) stringResource(R.string.conn_stop_search) else stringResource(R.string.conn_find_devices))
                        }
                    }
                }
                if (state.sessionEnabled && !direct && state.lanConnected) {
                    if (!noReply && !state.lanScanning && state.lanScanStatus.isNotBlank()) {
                        Text(state.lanScanStatus, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (ready) {
                            TextButton(onClick = { scope.launch { listState.animateScrollToItem(lanPeersSectionIndex) } }) { Text(stringResource(R.string.conn_change_device)) }
                        }
                        TextButton(onClick = {
                            showManualAddress = true
                            scope.launch { listState.animateScrollToItem(manualAddressIndex) }
                        }) { Text(stringResource(R.string.conn_connect_ip_address)) }
                    }
                }
            }
        }
        if (showSessionSection) {
            item("session") {
                ConnectionStepSurface {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(if (manualPairing) stringResource(R.string.conn_other_device_session) else stringResource(R.string.conn_your_session), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (state.sessionExpired) {
                        Text(stringResource(R.string.conn_session_ended_hint), color = MaterialTheme.colorScheme.error)
                        if (!ready) Button(onClick = onRenewSession, enabled = !state.transferBusy && !state.sessionSyncing) { Text(stringResource(R.string.conn_renew_session)) }
                    } else if (!(manualPairing && showCredentials) && !(ready && waitingForApproval) &&
                        !(exchangeReady && com.example.wifidrop.presentation.isSessionSyncConfirmed(state.tokenSyncStatus))) {
                        // The open editor or the selected device already shows the next step.
                        if (state.tokenSyncStatus.isNotBlank()) {
                            Text(state.tokenSyncStatus, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        } else {
                            Text(stringResource(R.string.conn_credentials_or_approval_hint),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (ready && !state.sessionExpired && !manualPairing && !sessionSyncing) {
                        OutlinedButton(onClick = onSyncSession, enabled = canChoosePeer) { Text(stringResource(R.string.conn_sync_session)) }
                    }
                    TextButton(onClick = { showCredentials = !showCredentials }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showCredentials) stringResource(R.string.conn_hide_code_pin) else stringResource(R.string.conn_show_code_pin), Modifier.weight(1f))
                        Icon(if (showCredentials) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    if (state.credentialDraft != null && !showCredentials) {
                        Text(stringResource(R.string.session_review_changes), style = MaterialTheme.typography.bodySmall)
                    }
                    if (showCredentials) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SessionFieldEditor(state, ready, onTokenChange, onPinChange, onCopyToken,
                            onPasteToken, onDiscardSessionChanges) {
                            if (onConfirmManualSession()) {
                                showCredentials = false
                                if (ready) scope.launch { listState.animateScrollToItem(2) }
                            }
                        }
                    }
                }
            }
        }
        if (state.sessionEnabled && direct && state.permissionGranted && state.p2pEnabled && !linked && state.peers.isNotEmpty()) {
            item("direct-peers-title") { ConnectionSectionTitle(stringResource(R.string.conn_nearby_devices)) }
            items(state.peers, key = { "direct:" + it.address }) { peer ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(peer.name.ifBlank { stringResource(R.string.conn_nearby_android) }, fontWeight = FontWeight.SemiBold)
                        Text(peerStatusLabel(peer.status), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = { onConnectToPeer(peer.address) },
                            enabled = peer.status == WifiP2pDevice.AVAILABLE || peer.status == WifiP2pDevice.FAILED,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.conn_connect_this_device)) }
                    }
                }
            }
        }
        if (state.sessionEnabled && !direct && state.lanConnected) {
            item("lan-peers-title") {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConnectionSectionTitle(stringResource(R.string.conn_network_devices))
                    TextButton(onClick = if (state.lanScanning) onCancelScan else onScan) {
                        Icon(if (state.lanScanning) Icons.Rounded.Close else Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(if (state.lanScanning) stringResource(R.string.conn_stop) else stringResource(R.string.conn_refresh), Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (peers.isEmpty() && !state.lanScanning && !ready) {
                item("no-lan-peers") {
                    EmptyStateBlock(
                        title = stringResource(R.string.conn_no_devices_yet),
                        body = stringResource(if (state.vpnActive) R.string.lan_vpn_help else R.string.conn_no_devices_hint)
                    )
                }
            }
            items(peers, key = { "lan:" + it.ip }) { peer ->
                val unanswered = peer.ip in state.lanUnansweredIps
                val selected = !unanswered && state.resolvedTargetIp == peer.ip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(peer.label.ifBlank { peer.ip }, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (peer.trusted) stringResource(R.string.conn_remembered_ip, peer.ip) else peer.ip, style = MaterialTheme.typography.bodySmall, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (unanswered) Text(stringResource(R.string.conn_last_search_no_reply),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!canChoosePeer && !sessionSyncing) Text(
                            stringResource(when {
                                state.transferBusy -> R.string.session_wait_transfer
                                state.sessionExpired -> R.string.conn_renew_continue
                                else -> R.string.session_review_changes
                            }),
                            style = MaterialTheme.typography.bodySmall)
                        when {
                            unanswered -> FilledTonalButton(onClick = onScan, enabled = !state.lanScanning,
                                modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(if (state.lanScanning) R.string.conn_searching_network else R.string.conn_search_again))
                            }
                            selected && manualPairing -> FilledTonalButton(onClick = {
                                showCredentials = true
                                scope.launch { listState.animateScrollToItem(3) }
                            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.conn_enter_code_pin)) }
                            else -> FilledTonalButton(onClick = { selectPeer(peer.ip) }, enabled = canChoosePeer,
                                modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(if (selected) R.string.conn_sync_this_device else R.string.conn_connect_this_device))
                            }
                        }
                    }
                }
            }
            item("manual-address") {
                ConnectionStepSurface {
                    TextButton(onClick = { showManualAddress = !showManualAddress }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showManualAddress) stringResource(R.string.conn_hide_ip_address) else stringResource(R.string.conn_connect_ip_address), Modifier.weight(1f))
                        Icon(if (showManualAddress) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    if (showManualAddress) {
                        val canConnect = manualAddressDraft.isNotBlank() && !invalidAddress && canChoosePeer
                        val connect = { if (canConnect) selectPeer(manualAddressDraft) }
                        OutlinedTextField(
                            value = manualAddressDraft,
                            onValueChange = { manualAddressDraft = it.trim().replace(',', '.') },
                            modifier = Modifier.fillMaxWidth().onAddressEnter(connect),
                            label = { Text(stringResource(R.string.conn_other_device_ip)) },
                            placeholder = { Text(stringResource(R.string.conn_ip_example)) },
                            supportingText = { Text(if (ownAddress) stringResource(R.string.session_own_address)
                                else if (invalidAddress) stringResource(R.string.conn_invalid_ip_hint)
                                else stringResource(R.string.conn_ip_location_hint)) },
                            isError = invalidAddress,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { connect() })
                        )
                        Button(onClick = connect, enabled = canConnect) { Text(stringResource(R.string.conn_connect_ip)) }
                    }
                }
            }
        }
        state.pendingTrust?.let { request ->
            item("pending-trust") {
                ConnectionStepSurface {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.conn_recognize_device), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(stringResource(R.string.conn_peer_and_ip, request.label, request.ip))
                    Text(stringResource(R.string.conn_verify_sender_hint), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { onTrustPeer(request) }) { Text(stringResource(R.string.conn_trust_device)) }
                }
            }
        }
        if (!direct && state.lanConnected && state.favoritePeers.any { !it.lastKnownIp.isNullOrBlank() }) {
            item("favorites-title") { ConnectionSectionTitle(stringResource(R.string.conn_favorites)) }
            items(state.favoritePeers.filter { !it.lastKnownIp.isNullOrBlank() }, key = { "favorite:" + it.id }) { peer ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(TrustedPeerStore.displayName(peer), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.conn_last_ip, peer.lastKnownIp.orEmpty()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val ip = peer.lastKnownIp.orEmpty()
                        TextButton(onClick = { selectPeer(ip) },
                            enabled = canChoosePeer && isValidManualConnectionAddress(ip) && !state.isLocalAddress(ip)) {
                            Text(stringResource(R.string.conn_connect_favorite))
                        }
                    }
                }
            }
        }
        val suggestionId = state.favoriteSuggestionPeerId
        if (ready && !suggestionId.isNullOrBlank()) {
            item("favorite-suggestion") {
                ConnectionStepSurface {
                    Text(stringResource(R.string.conn_find_faster), fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.conn_save_favorite_hint, state.favoriteSuggestionLabel ?: stringResource(R.string.conn_this_device_lowercase)), style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalButton(onClick = { onSaveFavorite(suggestionId) }) { Text(stringResource(R.string.conn_save_favorite)) }
                        TextButton(onClick = { onSkipFavorite(suggestionId) }) { Text(stringResource(R.string.conn_not_now)) }
                    }
                }
            }
        }
        if (state.trustedPeers.isNotEmpty()) {
            item("remembered-peers-toggle") {
                TextButton(onClick = { showRememberedPeers = !showRememberedPeers }) {
                    Text(if (showRememberedPeers) stringResource(R.string.conn_hide_remembered) else stringResource(R.string.conn_manage_remembered))
                }
            }
            if (showRememberedPeers) {
                items(state.trustedPeers, key = { "remembered:" + it.id }) { peer ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(TrustedPeerStore.displayName(peer), fontWeight = FontWeight.SemiBold)
                            peer.lastKnownIp?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            TextButton(onClick = { onRequestForgetPeer(peer.id) }) {
                                Text(stringResource(R.string.conn_forget_device), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item("connection-help") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showConnectionHelp = !showConnectionHelp }) { Text(if (showConnectionHelp) stringResource(R.string.conn_close_help) else stringResource(R.string.conn_missing_device_help)) }
                if (showConnectionHelp) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!direct && state.vpnActive) Text(stringResource(R.string.lan_vpn_help),
                                style = MaterialTheme.typography.bodyMedium)
                            Text(if (direct) stringResource(R.string.conn_help_direct)
                                else stringResource(R.string.conn_help_lan), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStepSurface(active: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) { content() }
        }
    }
}

@Composable
private fun ConnectionSectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 12.dp).semantics { heading() })
}

@Composable
private fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    MaterialButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(12.dp), content = content)
}

@Composable
private fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    MaterialFilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        content = content
    )
}

@Composable
private fun OutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    MaterialOutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(12.dp), content = content)
}

@Composable
private fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    MaterialTextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled, content = content)
}

@Composable
internal fun DirectActionFailure(status: String) {
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        Text(stringResource(R.string.session_direct_retry), style = MaterialTheme.typography.bodySmall)
    }
}

// Some physical keyboards send a key event instead of the IME's Go/Search action.
@Composable
internal fun Modifier.onAddressEnter(submit: () -> Unit): Modifier {
    var held by remember { mutableStateOf<Int?>(null) }
    return onFocusChanged { if (!it.isFocused) held = null }.onPreviewKeyEvent { event ->
        val key = event.nativeKeyEvent
        if (key.keyCode != android.view.KeyEvent.KEYCODE_ENTER && key.keyCode != android.view.KeyEvent.KEYCODE_NUMPAD_ENTER) {
            false
        } else {
            if (key.action == android.view.KeyEvent.ACTION_DOWN && key.repeatCount == 0) {
                held = key.keyCode.takeIf { key.hasNoModifiers() }
            } else if (key.action == android.view.KeyEvent.ACTION_UP) {
                val confirmed = held == key.keyCode && !key.isCanceled && key.hasNoModifiers()
                held = null
                if (confirmed) submit()
            }
            true
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedDestinationEditor(
    state: P2pScreenState,
    edit: String?,
    onEdit: (String?) -> Unit,
    onApply: (String) -> Unit
) {
    val focus = LocalFocusManager.current
    val value = edit ?: state.targetIp
    val own = state.isLocalAddress(value)
    val invalid = value.isNotBlank() && (own || !isValidManualConnectionAddress(value))
    val applyEnabled = edit != null && !invalid && state.canChoosePeer
    val apply = { if (applyEnabled) { focus.clearFocus(); onApply(value) } }
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val next = input.trim().replace(',', '.').take(64)
            onEdit(next.takeUnless { it == state.targetIp })
        },
        label = { Text(stringResource(R.string.shell_destination_ip)) },
        singleLine = true, readOnly = !state.canChoosePeer, isError = invalid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { apply() }),
        modifier = Modifier.fillMaxWidth().onAddressEnter(apply)
    )
    val hint = when {
        own -> R.string.session_own_address
        invalid -> R.string.conn_invalid_ip_hint
        state.transferBusy -> R.string.session_wait_transfer
        state.credentialDraft != null -> R.string.session_review_changes
        state.sessionExpired -> R.string.conn_renew_continue
        else -> null
    }
    if (hint != null) Text(stringResource(hint), style = MaterialTheme.typography.bodySmall,
        color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    if (edit != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = apply, enabled = applyEnabled) {
                Text(stringResource(if (value.isEmpty()) R.string.session_clear_address else R.string.session_use_address))
            }
            TextButton(onClick = { focus.clearFocus(); onEdit(null) }) {
                Text(stringResource(R.string.shell_cancel))
            }
        }
    }
}

internal fun isOwnConnectionAddress(value: String, local: String?): Boolean =
    local != null && canonicalPeerAddress(value)?.let { it == canonicalPeerAddress(local) } == true

internal fun isValidManualConnectionAddress(value: String): Boolean = canonicalPeerAddress(value) != null

internal fun canonicalPeerAddress(value: String): String? {
    val address = value.trim()
    if (address.length !in 7..15 || !com.example.wifidrop.presentation.isAutomaticConnectionAddress(address)) return null
    val octets = address.split('.')
    if (octets.any { it.length > 3 }) return null
    return octets.joinToString(".") { it.toInt().toString() }
}
