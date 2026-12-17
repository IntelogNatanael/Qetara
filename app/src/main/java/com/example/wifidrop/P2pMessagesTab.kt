package com.example.wifidrop

import com.example.wifidrop.protocol.limitedUtf16
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun P2pMessagesTab(
    state: P2pScreenState,
    activeChannel: ChatChannel,
    experience: P2pChatExperienceState,
    onSetGlobalLanJoined: (Boolean) -> Unit,
    onAutoDownloadChannelFilesChange: (Boolean) -> Unit,
    onOpenConnectTab: () -> Unit,
    onChatDraftChange: (String) -> Unit,
    onSelectChatDirectPeer: (String) -> Unit,
    onDownloadChannelFileOffer: (ChatMessageEntry) -> Unit,
    onPickFile: () -> Unit,
    onClearSelectedFiles: () -> Unit,
    onReviewSelectedFiles: () -> Unit,
    onSendMessage: () -> Unit,
    onRetryMessage: (String) -> Unit,
    onCancelQueuedMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onClearMessages: (ChatHistorySelection) -> Unit,
    onSyncToken: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val searchFocusRequester = remember { FocusRequester() }
    val chatCoroutineScope = rememberCoroutineScope()
    var searchVisible by rememberSaveable(activeChannel) { mutableStateOf(false) }
    var messageQuery by rememberSaveable(activeChannel) { mutableStateOf("") }
    var channelOptionsExpanded by rememberSaveable(activeChannel) { mutableStateOf(false) }
    var newMessagesCount by remember(activeChannel) { mutableIntStateOf(0) }
    var knownMessageIds by remember(activeChannel) { mutableStateOf<Set<String>?>(null) }
    val latestTolerance = with(LocalDensity.current) { 24.dp.roundToPx() }
    val atLatestMessage by remember(listState, latestTolerance) {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset <= latestTolerance }
    }
    var composerMoreExpanded by remember(activeChannel) { mutableStateOf(false) }
    var clearSnapshot by rememberSaveable(activeChannel) { mutableStateOf<List<String>?>(null) }
    var pendingDeleteMessageId by rememberSaveable(activeChannel) { mutableStateOf<String?>(null) }
    val closeSearch = {
        focusManager.clearFocus()
        messageQuery = ""
        searchVisible = false
    }
    BackHandler(enabled = searchVisible, onBack = closeSearch)
    val queuePendingCount = state.sendQueue.count {
        it.status == SendQueueStatus.QUEUED ||
            it.status == SendQueueStatus.PAUSED ||
            it.status == SendQueueStatus.RETRY_WAIT
    }
    val queueRunningCount = state.sendQueue.count { it.status == SendQueueStatus.RUNNING }
    val queueFailedCount = state.sendQueue.count { it.status == SendQueueStatus.FAILED }
    val p2pLinked = state.connection?.groupFormed == true
    val isP2pHost = state.connection?.isGroupOwner == true
    val isGlobalChat = activeChannel == ChatChannel.GLOBAL
    val channelTitle = when {
        isGlobalChat -> appString(R.string.msg_channel_wifi)
        else -> appString(R.string.msg_chat)
    }
    val globalLanJoined = state.globalLanJoined
    val globalDeviceCountLabel = deviceCountLabel(state.globalChatPeerCount)
    // Keep choices in a stable order while announcements refresh lastSeenAtMs.
    val directLanPeers = remember(state.knownServicePeers, state.lanLocalIp, state.localLanAddresses) {
        state.knownServicePeers
            .filter { isValidManualConnectionAddress(it.ip) && !state.isLocalAddress(it.ip) }
            .distinctBy { it.ip }
            .sortedWith(chatRecipientOrder)
    }
    val directWifiPeers = remember(state.chatDirectAvailablePeers) {
        state.chatDirectAvailablePeers
            .filter { it.ip.isNotBlank() }
            .distinctBy { it.ip }
            .sortedWith(chatRecipientOrder)
    }
    val activeScope = when {
        isGlobalChat -> ChatMessageScope.GLOBAL_LAN
        else -> ChatMessageScope.DIRECT
    }
    val filteredMessages = state.chatMessages.filter { entry ->
        entry.scope == activeScope
    }
    val recentMessages = remember(filteredMessages, messageQuery) {
        val query = messageQuery.trim()
        if (query.isBlank()) filteredMessages else filteredMessages.filter { message ->
            message.text.contains(query, ignoreCase = true) ||
                message.peerLabel?.contains(query, ignoreCase = true) == true
        }
    }
    val directChatMode = state.chatDirectTargetMode ?: state.activeConnectionMode
    val isDirectWifiMode = !isGlobalChat && directChatMode == ConnectionMode.WIFI_DIRECT
    val directTargetCount = state.chatDirectTargetIps.size
    val directTargetLabel = state.chatDirectTargetLabel ?: state.chatDirectTargetIp
    val directSelectionSummary = when {
        directTargetCount > 1 -> appQuantityString(R.plurals.msg_devices_count, directTargetCount, directTargetCount)
        directTargetLabel != null -> directTargetLabel
        else -> state.chatDirectTargetIps.firstOrNull()
    }
    val directChannelReady = when {
        directChatMode == ConnectionMode.WIFI_DIRECT -> state.chatDirectTargetIps.isNotEmpty()
        else -> !state.chatDirectTargetIp.isNullOrBlank()
    }
    val availablePeers = when {
        isGlobalChat -> emptyList()
        isDirectWifiMode -> directWifiPeers
        else -> directLanPeers
    }
    var choosingRecipient by remember(activeChannel, directChatMode) { mutableStateOf(false) }
    val canPickRecipient = availablePeers.any { it.ip != state.chatDirectTargetIp } ||
        (isDirectWifiMode && directTargetCount > 1 && availablePeers.isNotEmpty())
    // On a LAN several peers can share a display name. Keep their addresses distinct
    // both while choosing a recipient and while typing with the full header collapsed.
    val distinguishingIp = state.chatDirectTargetIp?.takeIf { ip ->
        directTargetCount <= 1 && !directTargetLabel.isNullOrBlank() && availablePeers.any {
            it.ip != ip && it.label.trim().equals(directTargetLabel.trim(), ignoreCase = true)
        }
    }
    val globalChannelReady = state.lanConnected && globalLanJoined
    val channelReady = when {
        isGlobalChat -> globalChannelReady
        else -> directChannelReady
    }
    val directSessionUnconfirmed = !isGlobalChat && directChannelReady && !state.chatSessionReady
    val showChannelJoinPrompt = isGlobalChat && !channelReady
    val hasMessages = recentMessages.isNotEmpty()
    val hasComposerPayload = state.chatDraft.isNotBlank() || state.selectedFilesCount > 0
    val sendButtonLabel = appString(R.string.msg_send)
    val directNotReadyTitle = when {
        isDirectWifiMode && !state.permissionGranted ->
            appString(R.string.msg_permission_missing)
        isDirectWifiMode && !state.p2pEnabled ->
            appString(R.string.msg_open_system_wifi)
        isDirectWifiMode && state.directCreatingGroup ->
            appString(R.string.msg_link_created_here)
        isDirectWifiMode && state.directConnecting ->
            appString(R.string.msg_joining_link)
        isDirectWifiMode && p2pLinked && directWifiPeers.isNotEmpty() ->
            appString(R.string.msg_choose_devices)
        isDirectWifiMode && p2pLinked ->
            appString(R.string.msg_waiting_participants)
        isDirectWifiMode && state.directDiscovering && state.peers.isNotEmpty() ->
            appString(R.string.msg_choose_device)
        isDirectWifiMode && state.directDiscovering ->
            appString(R.string.msg_searching_devices)
        isDirectWifiMode ->
            appString(R.string.msg_direct_not_ready)
        else ->
            appString(R.string.msg_choose_device)
    }
    val directNotReadyBody = when {
        isDirectWifiMode && !state.permissionGranted ->
            appString(R.string.msg_permission_connect)
        isDirectWifiMode && !state.p2pEnabled ->
            appString(R.string.msg_system_wifi_help)
        isDirectWifiMode && state.directCreatingGroup ->
            appString(R.string.msg_other_device_find)
        isDirectWifiMode && state.directConnecting ->
            appString(R.string.msg_wait_linking)
        isDirectWifiMode && p2pLinked && directWifiPeers.isNotEmpty() ->
            appString(R.string.msg_choose_group_recipient)
        isDirectWifiMode && p2pLinked ->
            appString(R.string.msg_session_devices_appear)
        isDirectWifiMode && state.directDiscovering && state.peers.isNotEmpty() ->
            appString(R.string.msg_open_connect_choose)
        isDirectWifiMode && state.directDiscovering ->
            appString(R.string.msg_keep_other_link_open)
        isDirectWifiMode ->
            appString(R.string.msg_create_link_first)
        else ->
            appString(R.string.msg_choose_chat_device_first)
    }
    val showDirectSetupCard = !isGlobalChat && !directChannelReady
    val composerPlaceholder = when {
        state.selectedFilesCount > 0 -> appString(R.string.msg_optional_message)
        isGlobalChat -> appString(R.string.msg_channel_message)
        showDirectSetupCard -> appString(R.string.msg_direct_ready_placeholder)
        directTargetCount > 1 -> appQuantityString(R.plurals.msg_message_devices_count, directTargetCount, directTargetCount)
        !directSelectionSummary.isNullOrBlank() -> appString(R.string.msg_message_destination, directSelectionSummary ?: appString(R.string.msg_this_device))
        else -> appString(R.string.msg_write_message)
    }

    val sendDisabledReason = when {
        !state.sessionEnabled -> appString(R.string.msg_enable_session_to_send)
        isGlobalChat && !state.lanConnected -> appString(R.string.msg_channel_needs_wifi)
        isGlobalChat && !globalLanJoined -> appString(R.string.msg_join_to_write)
        isGlobalChat && state.selectedFilesCount > 0 && state.globalChatPeerCount <= 0 ->
            appString(R.string.msg_no_channel_recipients)
        isGlobalChat && state.chatDraft.isBlank() && state.selectedFilesCount <= 0 -> appString(R.string.msg_write_or_attach)
        !hasComposerPayload -> appString(R.string.msg_write_or_attach)
        state.sessionExpired -> appString(R.string.msg_expired_renew)
        directSessionUnconfirmed -> appString(R.string.msg_confirm_receiver_session)
        !isGlobalChat && directChatMode == ConnectionMode.WIFI_DIRECT && state.chatDirectTargetIps.isEmpty() ->
            appString(R.string.msg_choose_group_at_least_one)
        !isGlobalChat && directChatMode == ConnectionMode.WIFI_DIRECT && state.selectedFilesCount > 0 && state.chatDirectTargetIps.size > 1 ->
            appString(R.string.msg_direct_attachments_single)
        !isGlobalChat && directChatMode == ConnectionMode.WIFI_DIRECT &&
            state.selectedFilesCount > 0 &&
            !isP2pHost &&
            state.chatDirectTargetIps.singleOrNull() != state.connection?.groupOwnerAddress ->
            appString(R.string.msg_client_files_host_only)
        !isGlobalChat && !directChannelReady -> when (directChatMode) {
            ConnectionMode.WIFI_DIRECT -> appString(R.string.msg_prepare_direct_first)
            ConnectionMode.LAN -> appString(R.string.msg_choose_lan_direct)
        }
        else -> null
    }
    val composerNotice = when {
        hasComposerPayload && sendDisabledReason != null -> sendDisabledReason
        state.sessionExpired -> appString(R.string.msg_renew_to_send)
        isGlobalChat && state.selectedFilesCount > 0 && state.globalChatPeerCount <= 0 ->
            appString(R.string.msg_wait_channel_peer_files)
        isGlobalChat && state.selectedFilesCount > 0 ->
            appQuantityString(R.plurals.msg_channel_download_recipients, state.globalChatPeerCount, state.globalChatPeerCount)
        else -> null
    }
    val chatStarterTitle = when {
        state.sessionExpired -> appString(R.string.msg_session_expired)
        directSessionUnconfirmed -> appString(R.string.msg_session_unconfirmed)
        else -> appString(R.string.msg_ready)
    }
    val chatStarterBody = when {
        directSessionUnconfirmed -> when {
            !state.sessionEnabled -> appString(R.string.msg_enable_session_to_send)
            state.sessionExpired -> appString(R.string.msg_renew_to_send)
            else -> appString(R.string.msg_confirm_receiver_session)
        }
        directTargetCount > 1 ->
            appQuantityString(R.plurals.msg_devices_ready_hint, directTargetCount, directTargetCount)
        else -> appString(R.string.msg_device_ready_hint)
    }
    val directModeName = if (isDirectWifiMode) "Wi-Fi Direct" else "Wi-Fi LAN"
    val chatHeaderSummary = when {
        isGlobalChat && !state.lanConnected -> appString(R.string.msg_no_local_network)
        isGlobalChat && !globalLanJoined -> appString(R.string.msg_not_joined)
        isGlobalChat && state.globalChatPeerCount <= 0 -> appString(R.string.msg_alone_channel)
        isGlobalChat -> globalDeviceCountLabel
        directTargetCount > 1 -> appQuantityString(R.plurals.msg_direct_group_summary, directTargetCount, directTargetCount)
        directChannelReady -> distinguishingIp ?: appString(R.string.msg_direct_mode, directModeName)
        else -> appString(R.string.msg_one_to_one_mode, directModeName)
    }
    val chatHeaderTitle = when {
        isGlobalChat -> channelTitle
        isDirectWifiMode -> appString(R.string.msg_direct_chat)
        else -> appString(R.string.msg_lan_direct)
    }
    val visibleChatHeaderTitle = if (!isGlobalChat && directChannelReady && directTargetCount <= 1) {
        directSelectionSummary ?: chatHeaderTitle
    } else chatHeaderTitle
    val channelHelperText = when {
        isGlobalChat && !state.lanConnected -> appString(R.string.msg_connect_wifi_to_view)
        isGlobalChat && !globalLanJoined -> appString(R.string.msg_join_network_channel)
        !isGlobalChat && !directChannelReady -> when (directChatMode) {
            ConnectionMode.WIFI_DIRECT -> when {
                !state.permissionGranted -> appString(R.string.msg_grant_direct_permission)
                !state.p2pEnabled -> appString(R.string.msg_open_wifi_to_continue)
                p2pLinked -> appString(R.string.msg_choose_group_devices)
                else -> appString(R.string.msg_create_find_direct)
            }
            ConnectionMode.LAN -> appString(R.string.msg_choose_one_to_one_lan)
        }
        else -> null
    }
    val baseOperationalNotice = when {
        composerNotice != null -> composerNotice
        state.messageStatus.isNotBlank() &&
            !com.example.wifidrop.presentation.isMessageTimelineStatus(state.messageStatus) -> state.messageStatus.limitedUtf16(120)
        else -> null
    }
    val operationalNotice = baseOperationalNotice?.takeIf {
        (hasMessages || isGlobalChat || it != chatStarterBody) && it != channelHelperText
    }
    val operationalNoticeIsError = operationalNotice != null && (
        state.sessionExpired ||
            (isGlobalChat && !state.lanConnected) ||
            com.example.wifidrop.presentation.isMessageStatusFailure(state.messageStatus)
        )
    val approvalPending = com.example.wifidrop.presentation.isSessionSyncApprovalRequired(state.tokenSyncStatus)
    val syncFailed = com.example.wifidrop.presentation.isSessionSyncFailure(state.tokenSyncStatus)
    val showSyncButton = !state.chatSessionReady && state.sessionEnabled && !state.sessionExpired &&
        !state.sessionSyncing && experience.showSyncAction && (syncFailed || approvalPending)
    val queueHeadline = when {
        queueRunningCount > 0 -> appString(R.string.msg_queue_active)
        queueFailedCount > 0 -> appString(R.string.msg_needs_attention)
        queuePendingCount > 0 -> appString(R.string.msg_queue_ready)
        else -> null
    }
    val queueSummary = buildList {
        if (queueRunningCount > 0) add(appQuantityString(R.plurals.msg_queue_running_count, queueRunningCount, queueRunningCount))
        if (queuePendingCount > 0) add(appQuantityString(R.plurals.msg_queue_pending_count, queuePendingCount, queuePendingCount))
        if (queueFailedCount > 0) add(appQuantityString(R.plurals.msg_queue_retry_count, queueFailedCount, queueFailedCount))
    }.joinToString(" · ")
    val featuredQueueItem = state.sendQueue.firstOrNull()
    val sectionCardColors = CardDefaults.elevatedCardColors(
        containerColor = MaterialTheme.colorScheme.background
    )
    val quietPanelColor = MaterialTheme.colorScheme.surfaceContainerLow

    // Read the position before LazyColumn preserves the old bubble's key on the next layout.
    // Reading it inside the effect would make an insertion look like a user scrolling up.
    val wasFollowing = atLatestMessage
    LaunchedEffect(activeChannel, filteredMessages.firstOrNull()?.id) {
        val previous = knownMessageIds
        knownMessageIds = filteredMessages.mapTo(mutableSetOf()) { it.id }
        if (filteredMessages.isEmpty()) newMessagesCount = 0
        if (previous != null && channelReady && messageQuery.isBlank()) {
            val added = filteredMessages.takeWhile { it.id !in previous }
            if (added.isNotEmpty()) {
                if (wasFollowing || added.any { it.direction == ChatMessageDirection.OUTGOING }) {
                    listState.requestScrollToItem(0)
                    newMessagesCount = 0
                } else {
                    newMessagesCount += added.size
                }
            }
        }
    }
    LaunchedEffect(atLatestMessage) { if (atLatestMessage) newMessagesCount = 0 }
    LaunchedEffect(messageQuery, activeChannel, channelReady) {
        newMessagesCount = 0
        listState.requestScrollToItem(0)
    }
    val goToLatest: () -> Unit = {
        composerMoreExpanded = false
        newMessagesCount = 0
        chatCoroutineScope.launch { listState.animateScrollToItem(0) }
    }
    LaunchedEffect(searchVisible) {
        if (searchVisible) searchFocusRequester.requestFocus()
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxSize(),
        colors = sectionCardColors,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp)
    ) {
        val sectionLabel = when {
            !channelReady && hasMessages -> appString(R.string.msg_saved_history)
            showChannelJoinPrompt -> null
            hasMessages -> if (messageQuery.isNotBlank()) appString(R.string.msg_saved_results) else if (isGlobalChat) appString(R.string.msg_messages) else appString(R.string.msg_direct_history)
            else -> null
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val compactImeViewport = keyboardVisible && maxHeight < 220.dp
            // An empty list has nothing to keep visible above the keyboard. Let the editor
            // use the remaining space after the recipient and confirmation action are measured.
            val composerMaxHeight = if (compactImeViewport || (keyboardVisible && !hasMessages)) maxHeight
                else (maxHeight * 0.62f).coerceAtLeast(128.dp).coerceAtMost(maxHeight)
            Column(
                modifier = Modifier.fillMaxSize().padding(if (keyboardVisible || largeText) 8.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (keyboardVisible || largeText) 8.dp else 16.dp)
            ) {
                // Keep this field in the same composition slot when the keyboard opens.
                // The regular header is collapsed for both message writing and search.
                if (searchVisible) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = messageQuery,
                            onValueChange = { messageQuery = it.limitedUtf16(160) },
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester),
                            singleLine = true,
                            label = { Text(appString(R.string.msg_search_text_device)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = closeSearch, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = appString(R.string.msg_close_search))
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Text(
                            appQuantityString(R.plurals.msg_messages_found_count, recentMessages.size, recentMessages.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!keyboardVisible && !searchVisible) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(
                            modifier = Modifier.widthIn(min = 160.dp).weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                visibleChatHeaderTitle,
                                fontWeight = FontWeight.Bold,
                                style = if (largeText) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                maxLines = if (largeText) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics {
                                    heading()
                                    if (largeText) contentDescription = if (visibleChatHeaderTitle == chatHeaderTitle) chatHeaderTitle
                                        else "$chatHeaderTitle · $visibleChatHeaderTitle"
                                }
                            )
                            Text(
                                chatHeaderSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (largeText) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.semantics {
                                    if (largeText) contentDescription = chatHeaderSummary
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (directChannelReady && canPickRecipient) {
                                IconButton(onClick = { choosingRecipient = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Devices, contentDescription = appString(R.string.conn_change_device))
                                }
                            }
                            if (filteredMessages.isNotEmpty()) {
                                IconButton(onClick = { composerMoreExpanded = false; searchVisible = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Search, contentDescription = appString(R.string.msg_search_saved_messages))
                                }
                            }
                            if (isGlobalChat && globalLanJoined) {
                                TextButton(onClick = { onSetGlobalLanJoined(false) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(appString(R.string.msg_leave))
                                }
                            }
                            if (filteredMessages.isNotEmpty()) {
                                IconButton(onClick = {
                                    clearSnapshot = filteredMessages.map { it.id }
                                }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = appString(
                                        if (isGlobalChat) R.string.msg_delete_channel_history else R.string.msg_delete_direct_history
                                    ))
                                }
                            }
                        }
                    }
                } else if (!compactImeViewport && !searchVisible) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isGlobalChat) channelTitle else distinguishingIp ?: directSelectionSummary ?: chatHeaderTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.chatDraft.length >= CHAT_COUNT_THRESHOLD) {
                            ChatLengthCounter(state.chatDraft.length)
                        }
                    }
                }
                val chatContext: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!directChannelReady && canPickRecipient) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(availablePeers, key = { it.ip }) { peer ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onSelectChatDirectPeer(peer.ip) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = qetaraFilterChipColors(),
                                        label = {
                                            Column(Modifier.padding(vertical = 4.dp)) {
                                                if (peer.label.isNotBlank() && peer.label != peer.ip) {
                                                    Text(peer.label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.widthIn(max = 224.dp))
                                                }
                                                Text(peer.ip, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        if (!channelReady && hasMessages) {
                            ChatConnectionNotice(
                                title = if (isGlobalChat) {
                                    if (state.lanConnected) appString(R.string.msg_return_wifi_channel) else appString(R.string.msg_wifi_disconnected)
                                } else directNotReadyTitle,
                                body = when {
                                    isGlobalChat && !state.lanConnected -> appString(R.string.msg_saved_history_connect_wifi)
                                    isGlobalChat -> appString(R.string.msg_saved_history_join_channel)
                                    isDirectWifiMode -> directNotReadyBody
                                    else -> appString(R.string.msg_saved_history_choose_device)
                                },
                                actionLabel = if (isGlobalChat && state.lanConnected) appString(R.string.msg_join_wifi_channel) else appString(R.string.msg_go_connect),
                                onAction = if (isGlobalChat && state.lanConnected) {
                                    { onSetGlobalLanJoined(true) }
                                } else onOpenConnectTab
                            )
                        } else {
                            if (!showChannelJoinPrompt) {
                                val sessionNotice = when {
                                    state.sessionExpired && (isGlobalChat || hasMessages) -> R.string.msg_session_expired
                                    !isGlobalChat && directSessionUnconfirmed && state.sessionSyncing -> R.string.msg_syncing
                                    !isGlobalChat && directSessionUnconfirmed && approvalPending -> R.string.msg_pending
                                    else -> null
                                }
                                if (sessionNotice != null) {
                                    StatusChip(
                                        label = appString(sessionNotice),
                                        containerColor = if (state.sessionExpired) MaterialTheme.colorScheme.errorContainer
                                            else MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = if (state.sessionExpired) MaterialTheme.colorScheme.onErrorContainer
                                            else MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }

                                if (channelHelperText != null && !showDirectSetupCard) {
                                    Text(
                                        channelHelperText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (showSyncButton) {
                                    OutlinedButton(onClick = onSyncToken, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text(appString(R.string.msg_sync_session))
                                    }
                                }

                                if (isGlobalChat) {
                                    TextButton(onClick = { channelOptionsExpanded = !channelOptionsExpanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text(if (channelOptionsExpanded) appString(R.string.msg_hide_channel_options) else appString(R.string.msg_channel_options))
                                    }
                                    if (channelOptionsExpanded) {
                                        ChannelDownloadSettingsCard(
                                            autoDownload = state.autoDownloadChannelFiles,
                                            onAutoDownloadChange = onAutoDownloadChannelFilesChange,
                                            panelColor = quietPanelColor
                                        )
                                    }
                                }
                            }
                        }

                        if (operationalNotice != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (operationalNoticeIsError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    quietPanelColor
                                },
                                contentColor = if (operationalNoticeIsError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            ) {
                                Text(
                                    operationalNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (operationalNoticeIsError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = UiSpaceM, vertical = 10.dp)
                                )
                            }
                        }

                        if (state.sendQueue.isNotEmpty() && queueHeadline != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = quietPanelColor,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = UiSpaceM, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                queueHeadline,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (queueSummary.isNotBlank()) {
                                                Text(
                                                    queueSummary,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        StatusChip(
                                            label = "${state.sendQueue.size}",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    if (featuredQueueItem != null) {
                                        HorizontalDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    featuredQueueItem.fileName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    (featuredQueueItem.peerLabel ?: featuredQueueItem.targetIp)
                                                        .takeIf { it.isNotBlank() }
                                                        ?: featuredQueueItem.targetIp,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusChip(
                                                label = queueStatusLabel(featuredQueueItem.status),
                                                containerColor = queueStatusColor(featuredQueueItem.status),
                                                contentColor = queueStatusContentColor(featuredQueueItem.status)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (sectionLabel != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    sectionLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (hasMessages) {
                                    Text(
                                        "${recentMessages.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                    }
                }
                val newestAtBottom = channelReady && hasMessages
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        reverseLayout = newestAtBottom,
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top)
                    ) {
                        // Setup and saved history share one scroll area. Short histories stay
                        // beside their context instead of reserving most of the screen.
                        if (!newestAtBottom && !keyboardVisible && !searchVisible) {
                            item(key = "chat_context") { chatContext() }
                        }
                        if (hasMessages) {
                            items(recentMessages, key = { it.id }) { item ->
                                ChatMessageCard(
                                    item = item,
                                    onRetryMessage = onRetryMessage,
                                    onCancelQueuedMessage = onCancelQueuedMessage,
                                    onDownloadChannelFileOffer = { onDownloadChannelFileOffer(item) },
                                    onRequestDelete = { pendingDeleteMessageId = item.id },
                                    onShareMessage = { shareChatMessage(context, item) }
                                )
                            }
                        } else if (!keyboardVisible || searchVisible || showDirectSetupCard || showChannelJoinPrompt) {
                            // With the keyboard up the recipient and next action are already pinned.
                            // A full-height starter card here would be clipped behind the composer.
                            item(key = "chat_empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(UiSpaceM)
                                ) {
                                    when {
                                        messageQuery.isNotBlank() -> EmptyStateBlock(
                                            title = appString(R.string.msg_message_not_found),
                                            body = appString(R.string.msg_try_other_message_query),
                                            actionLabel = appString(R.string.msg_clear_search),
                                            onAction = { messageQuery = "" }
                                        )
                                        showDirectSetupCard -> {
                                            DirectChatSetupCard(
                                                title = directNotReadyTitle,
                                                body = directNotReadyBody
                                            )
                                            FilledTonalButton(
                                                onClick = onOpenConnectTab,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            ) {
                                                Text(appString(R.string.msg_go_connect))
                                            }
                                        }
                                        showChannelJoinPrompt -> {
                                            WifiChannelJoinCard(
                                                connectedToWifi = state.lanConnected,
                                                peerCount = state.globalChatPeerCount,
                                                onJoin = { onSetGlobalLanJoined(true) },
                                                onOpenConnectTab = onOpenConnectTab
                                            )
                                            ChannelDownloadSettingsCard(
                                                autoDownload = state.autoDownloadChannelFiles,
                                                onAutoDownloadChange = onAutoDownloadChannelFilesChange,
                                                panelColor = quietPanelColor
                                            )
                                        }
                                        isGlobalChat -> WifiChannelEmptyCard()
                                        else -> ChatStarterCard(chatStarterTitle, chatStarterBody)
                                    }
                                }
                            }
                        }
                        if (newestAtBottom && !keyboardVisible && !searchVisible) {
                            item(key = "chat_context") { chatContext() }
                        }
                    }
                }

                if (newMessagesCount > 0 && !atLatestMessage && channelReady && hasMessages &&
                    !compactImeViewport && !searchVisible && !directSessionUnconfirmed) {
                    FilledTonalButton(onClick = goToLatest, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(appQuantityString(R.plurals.msg_new_messages_count, newMessagesCount, newMessagesCount),
                            modifier = Modifier.padding(start = 8.dp).semantics {
                                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                            })
                    }
                }
                if (directSessionUnconfirmed && !searchVisible) {
                    TextButton(onClick = onOpenConnectTab,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        if (keyboardVisible && largeText) {
                            Text(appString(R.string.msg_review_session))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = appString(R.string.msg_go_connect),
                                modifier = Modifier.padding(start = 8.dp).size(20.dp)
                            )
                        } else {
                            Text(appString(R.string.msg_confirm_session_connect))
                        }
                    }
                }
                if (!searchVisible && !showDirectSetupCard && !showChannelJoinPrompt) {
                    val canAttach = !state.sessionExpired && if (isGlobalChat) {
                        state.lanConnected && globalLanJoined
                    } else {
                        directChannelReady && (directChatMode == ConnectionMode.LAN || isP2pHost ||
                            (state.chatDirectTargetIps.size == 1 &&
                                state.chatDirectTargetIps.first() == state.connection?.groupOwnerAddress))
                    }
                    ChatComposerPanel(
                        draft = state.chatDraft,
                        maxHeight = composerMaxHeight,
                        keyboardVisible = keyboardVisible,
                        selectedFileNames = state.selectedFileNames,
                        selectedFilesCount = state.selectedFilesCount,
                        recoveryIncomplete = com.example.wifidrop.presentation.isIncompleteAttachmentRecovery(state.shareImportStatus),
                        placeholderText = composerPlaceholder,
                        destinationDescription = if (isGlobalChat) channelTitle else distinguishingIp ?: directSelectionSummary ?: chatHeaderTitle,
                        sendButtonLabel = sendButtonLabel,
                        composerEnabled = if (isGlobalChat) {
                            state.lanConnected && globalLanJoined && !state.sessionExpired
                        } else {
                            directChannelReady && !state.sessionExpired
                        },
                        sendEnabled = sendDisabledReason == null,
                        attachEnabled = canAttach,
                        onDraftChange = onChatDraftChange,
                        onPickFile = onPickFile,
                        onClearSelectedFiles = onClearSelectedFiles,
                        onReviewSelectedFiles = onReviewSelectedFiles,
                        onSend = onSendMessage,
                        onOpenMore = { composerMoreExpanded = true }
                    ) {
                        DropdownMenu(
                            expanded = composerMoreExpanded,
                            onDismissRequest = { composerMoreExpanded = false }
                        ) {
                            if (hasMessages && channelReady && !atLatestMessage && messageQuery.isBlank()) {
                                DropdownMenuItem(
                                    text = {
                                        Text(if (newMessagesCount > 0)
                                            appQuantityString(R.plurals.msg_new_messages_count, newMessagesCount, newMessagesCount)
                                        else appString(R.string.msg_latest_message))
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    onClick = goToLatest
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(appString(R.string.msg_attach_files)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = null
                                    )
                                },
                                enabled = canAttach,
                                onClick = {
                                    composerMoreExpanded = false
                                    onPickFile()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(appString(R.string.msg_clear_text)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = null
                                    )
                                },
                                enabled = state.chatDraft.isNotBlank(),
                                onClick = {
                                    composerMoreExpanded = false
                                    onChatDraftChange("")
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(if (state.selectedFilesCount > 1)
                                        appQuantityString(R.plurals.shell_review_files, state.selectedFilesCount, state.selectedFilesCount)
                                    else appString(R.string.msg_remove_attachments))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (state.selectedFilesCount > 1) Icons.Rounded.AttachFile else Icons.Rounded.Close,
                                        contentDescription = null
                                    )
                                },
                                enabled = state.selectedFilesCount > 0,
                                onClick = {
                                    composerMoreExpanded = false
                                    if (state.selectedFilesCount > 1) onReviewSelectedFiles() else onClearSelectedFiles()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // A dialog's IME may collapse the header. Keep the picker and its query outside that branch.
    if (choosingRecipient) {
        ChatRecipientDialog(
            peers = availablePeers,
            selectedIps = if (isDirectWifiMode) state.chatDirectTargetIps else listOfNotNull(state.chatDirectTargetIp),
            multiSelect = isDirectWifiMode,
            onSelect = onSelectChatDirectPeer,
            onDismiss = { choosingRecipient = false }
        )
    }
    if (pendingDeleteMessageId != null) {
        val pendingMessage = state.chatMessages.firstOrNull { it.id == pendingDeleteMessageId }
        QetaraAlertDialog(
            onDismissRequest = { pendingDeleteMessageId = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(appString(R.string.msg_delete_message)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(UiSpaceS)
                ) {
                    Text(appString(R.string.msg_delete_message_body))
                    Text(
                        pendingMessage?.text?.limitedUtf16(160).orEmpty().ifBlank { appString(R.string.msg_message_no_visible_content) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val id = pendingDeleteMessageId
                        pendingDeleteMessageId = null
                        if (id != null) onDeleteMessage(id)
                    }
                ) {
                    Text(appString(R.string.msg_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMessageId = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(appString(R.string.msg_cancel))
                }
            }
        )
    }

    clearSnapshot?.let { selectedIds ->
        QetaraAlertDialog(
            onDismissRequest = { clearSnapshot = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(appString(if (isGlobalChat) R.string.msg_delete_channel_history else R.string.msg_delete_direct_history)) },
            text = {
                Text(
                    appString(if (isGlobalChat) R.string.msg_clear_chat_body else R.string.msg_clear_direct_body),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        clearSnapshot = null
                        onClearMessages(ChatHistorySelection(activeChannel, selectedIds.toSet()))
                    }
                ) {
                    Text(appString(R.string.msg_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { clearSnapshot = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(appString(R.string.msg_cancel))
                }
            }
        )
    }
}

private val chatRecipientOrder = compareByDescending<KnownPeerSnapshot> { it.trusted }
    .thenBy { it.label }.thenBy { it.ip }

internal fun List<KnownPeerSnapshot>.matchingChatRecipients(input: String): List<KnownPeerSnapshot> {
    val query = input.trim()
    return if (query.isEmpty()) this else filter { peer ->
        peer.label.contains(query, ignoreCase = true) || peer.ip.contains(query)
    }
}

@Composable
private fun ChatRecipientDialog(
    peers: List<KnownPeerSnapshot>,
    selectedIps: List<String>,
    multiSelect: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val matches = remember(peers, query) { peers.matchingChatRecipients(query) }
    val list = rememberLazyListState()
    LaunchedEffect(query) { list.scrollToItem(0) }
    QetaraAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(appString(if (multiSelect) R.string.msg_choose_devices else R.string.msg_choose_device),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (peers.size > 5 || query.isNotEmpty()) {
                    val focus = LocalFocusManager.current
                    OutlinedTextField(
                        value = query, onValueChange = { query = it.limitedUtf16(96) },
                        label = { Text(appString(R.string.msg_recipient_filter)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                        trailingIcon = if (query.isEmpty()) null else ({
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = appString(R.string.msg_clear_search))
                            }
                        })
                    )
                }
                LazyColumn(state = list, modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (matches.isEmpty()) item {
                        Text(appString(R.string.msg_no_recipient_matches), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite })
                    }
                    items(matches, key = { it.ip }) { peer ->
                        val chosen = peer.ip in selectedIps
                        val select = {
                            if (!multiSelect) onDismiss()
                            if (multiSelect || !chosen) onSelect(peer.ip)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).then(
                                if (multiSelect) Modifier.toggleable(chosen, role = Role.Checkbox, onValueChange = { select() })
                                else Modifier.selectable(chosen, role = Role.RadioButton, onClick = select)
                            ),
                            color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = if (chosen) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    if (peer.label.isNotBlank() && peer.label != peer.ip) {
                                        Text(peer.label, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                            overflow = TextOverflow.Ellipsis, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium)
                                    }
                                    Text(peer.ip, style = MaterialTheme.typography.bodySmall)
                                }
                                if (multiSelect) Checkbox(checked = chosen, onCheckedChange = null)
                                else if (chosen) Icon(Icons.Rounded.Check, contentDescription = null)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(appString(if (multiSelect) R.string.shell_done else R.string.shell_close))
            }
        }
    )
}

@Composable
private fun ChatConnectionNotice(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun DirectChatSetupCard(
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChatEmptyIcon(Icons.Rounded.ChatBubbleOutline)
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WifiChannelJoinCard(
    connectedToWifi: Boolean,
    peerCount: Int,
    onJoin: () -> Unit,
    onOpenConnectTab: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (connectedToWifi) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (connectedToWifi) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        if (connectedToWifi) appString(R.string.msg_wifi_ready) else appString(R.string.msg_no_wifi),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    appString(R.string.msg_this_wifi_channel),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (connectedToWifi) {
                        if (peerCount > 0) {
                            appString(R.string.msg_join_write_network)
                        } else {
                            appString(R.string.msg_join_peers_appear)
                        }
                    } else {
                        appString(R.string.msg_connect_wifi_channel)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (connectedToWifi) {
                Button(
                    onClick = onJoin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(appString(R.string.msg_join_wifi_channel), Modifier.padding(start = 8.dp))
                }
            } else {
                OutlinedButton(
                    onClick = onOpenConnectTab,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(appString(R.string.msg_go_connect), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun WifiChannelEmptyCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChatEmptyIcon(Icons.Rounded.ChatBubbleOutline)
            Text(
                appString(R.string.msg_no_messages_yet),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                appString(R.string.msg_messages_appear_here),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChatEmptyIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(14.dp).size(28.dp)
        )
    }
}

@Composable
private fun ChatLengthCounter(length: Int) {
    val description = appString(R.string.msg_character_count, length)
    Text(
        text = appString(R.string.msg_character_fraction, length, CHAT_MAX_LENGTH),
        modifier = Modifier.semantics { contentDescription = description },
        style = MaterialTheme.typography.labelSmall, maxLines = 1,
        color = if (length >= CHAT_MAX_LENGTH) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ChatComposerPanel(
    draft: String,
    maxHeight: Dp,
    keyboardVisible: Boolean,
    selectedFileNames: List<String>,
    selectedFilesCount: Int,
    recoveryIncomplete: Boolean,
    placeholderText: String,
    destinationDescription: String,
    sendButtonLabel: String,
    composerEnabled: Boolean,
    sendEnabled: Boolean,
    attachEnabled: Boolean,
    onDraftChange: (String) -> Unit,
    onPickFile: () -> Unit,
    onClearSelectedFiles: () -> Unit,
    onReviewSelectedFiles: () -> Unit,
    onSend: () -> Unit,
    onOpenMore: () -> Unit,
    moreMenu: @Composable () -> Unit
) {
    val attachmentsLabel = appQuantityString(R.plurals.msg_files_ready_count, selectedFilesCount, selectedFilesCount)
    val largeText = LocalDensity.current.fontScale >= 1.5f
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (keyboardVisible || largeText) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if ((selectedFilesCount > 0 || recoveryIncomplete) && !keyboardVisible) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (recoveryIncomplete) {
                            if (selectedFilesCount > 0) appQuantityString(R.plurals.msg_attachments_partially_restored, selectedFilesCount, selectedFilesCount)
                            else appString(R.string.msg_attachments_not_restored)
                        } else attachmentsLabel + selectedFileNames.firstOrNull()?.let { " · $it" }.orEmpty(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = if (recoveryIncomplete) 2 else 1,
                        color = if (recoveryIncomplete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (recoveryIncomplete) {
                        TextButton(onClick = onPickFile, modifier = Modifier.heightIn(min = 48.dp)) { Text(appString(R.string.msg_choose)) }
                    } else if (selectedFilesCount > 1) {
                        TextButton(onClick = onReviewSelectedFiles, modifier = Modifier.heightIn(min = 48.dp)) { Text(appString(R.string.flash_review)) }
                    } else {
                        TextButton(onClick = onClearSelectedFiles, modifier = Modifier.heightIn(min = 48.dp)) { Text(appString(R.string.msg_remove)) }
                    }
                }
            }

            TextField(
                value = draft,
                onValueChange = onDraftChange,
                enabled = composerEnabled,
                placeholder = {
                    // Keep an empty composer compact at large font sizes. The editor's semantic
                    // description retains the complete destination; entered text still wraps below.
                    Text(placeholderText, maxLines = if (largeText) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 56.dp)
                    .semantics { contentDescription = appString(R.string.msg_write_destination, destinationDescription) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                // At high font scales the full counter wrapped to two lines and displaced the caret.
                // With the IME open the compact counter shares the destination row above the list.
                supportingText = if (!keyboardVisible && draft.length >= CHAT_COUNT_THRESHOLD) {
                    { ChatLengthCounter(draft.length) }
                } else null,
                maxLines = 4,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    disabledContainerColor = MaterialTheme.colorScheme.background,
                    errorContainerColor = MaterialTheme.colorScheme.background,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiSpaceS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (attachEnabled || selectedFilesCount > 0) {
                    IconButton(
                        onClick = onPickFile,
                        enabled = attachEnabled && composerEnabled,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = appString(R.string.msg_attach_files))
                    }
                }
                Button(
                    onClick = onSend,
                    enabled = sendEnabled,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        if (keyboardVisible && selectedFilesCount > 0) appString(R.string.msg_send_attachment_count, selectedFilesCount) else sendButtonLabel,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Box {
                    IconButton(onClick = onOpenMore, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = appString(R.string.msg_more_actions)
                        )
                    }
                    moreMenu()
                }
            }
        }
    }
}

@Composable
private fun ChatStarterCard(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ChatEmptyIcon(Icons.Rounded.ChatBubbleOutline)
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChannelDownloadSettingsCard(
    autoDownload: Boolean,
    onAutoDownloadChange: (Boolean) -> Unit,
    panelColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = panelColor,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = UiSpaceM, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                appString(R.string.msg_channel_downloads),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = autoDownload, role = Role.Checkbox, onValueChange = onAutoDownloadChange
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Checkbox(
                    checked = autoDownload,
                    onCheckedChange = null
                )
                Text(
                    appString(R.string.msg_channel_auto_download),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ChatMessageCard(
    item: ChatMessageEntry,
    onRetryMessage: (String) -> Unit,
    onCancelQueuedMessage: (String) -> Unit,
    onDownloadChannelFileOffer: () -> Unit,
    onRequestDelete: () -> Unit,
    onShareMessage: () -> Unit
) {
    var itemMoreExpanded by rememberSaveable(item.id) { mutableStateOf(false) }
    val clipboardContext = LocalContext.current
    var actionError by remember(item.id) { mutableStateOf<Int?>(null) }
    actionError?.let { message ->
        QetaraAlertDialog(
            onDismissRequest = { actionError = null },
            text = { Text(appString(message), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { actionError = null }) { Text(appString(R.string.shell_done)) }
            }
        )
    }
    val outgoing = item.direction == ChatMessageDirection.OUTGOING
    val failed = item.status == ChatMessageStatus.FAILED
    val pending = item.status == ChatMessageStatus.QUEUED || item.status == ChatMessageStatus.SENDING
    val channelFileOffer = remember(item.text) {
        (ChatMessageScopeCodec.decodeFromTransport(item.text) as? ChatMessageScopeCodec.DecodedChatPayload.FileOffer)?.offer
    }
    val contentColor = if (failed) MaterialTheme.colorScheme.onErrorContainer
        else if (outgoing) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (outgoing) 16.dp else 4.dp,
                bottomEnd = if (outgoing) 4.dp else 16.dp
            ),
            color = if (failed) MaterialTheme.colorScheme.errorContainer
                else if (outgoing) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
            contentColor = contentColor,
            border = if (outgoing || failed) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (outgoing) appString(R.string.msg_you) + (item.peerLabel?.takeIf { it.isNotBlank() }?.let { " → $it" } ?: "")
                        else item.peerLabel ?: appString(R.string.msg_device),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box {
                        IconButton(onClick = { itemMoreExpanded = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.MoreHoriz, contentDescription = appString(R.string.msg_message_actions), modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(expanded = itemMoreExpanded, onDismissRequest = { itemMoreExpanded = false }) {
                            if (channelFileOffer == null) {
                                DropdownMenuItem(
                                    text = { Text(appString(R.string.msg_copy_text)) },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        itemMoreExpanded = false
                                        runCatching {
                                            copySensitiveText(clipboardContext, appString(R.string.msg_qetara_message), item.text)
                                        }.onFailure { actionError = R.string.flash_text_copy_failed }
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(appString(R.string.msg_share_message)) },
                                leadingIcon = { Icon(Icons.Rounded.IosShare, contentDescription = null) },
                                onClick = {
                                    itemMoreExpanded = false
                                    runCatching { onShareMessage() }.onFailure { actionError = R.string.external_share_unavailable }
                                }
                            )
                            if (outgoing && failed) {
                                DropdownMenuItem(
                                    text = { Text(appString(R.string.msg_retry_send)) },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                    onClick = { itemMoreExpanded = false; onRetryMessage(item.id) }
                                )
                            }
                            if (outgoing && pending) {
                                DropdownMenuItem(
                                    text = { Text(appString(R.string.msg_cancel_send)) },
                                    leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                    onClick = { itemMoreExpanded = false; onCancelQueuedMessage(item.id) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(appString(R.string.msg_delete_from_device)) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = { itemMoreExpanded = false; onRequestDelete() }
                            )
                        }
                    }
                }
                if (channelFileOffer != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(channelFileOffer.fileName, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (channelFileOffer.fileSizeBytes >= 0) formatBytes(channelFileOffer.fileSizeBytes) else appString(R.string.msg_size_unavailable),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    if (!outgoing) {
                        FilledTonalButton(onClick = onDownloadChannelFileOffer, modifier = Modifier.heightIn(min = 48.dp)) { Text(appString(R.string.msg_download_file)) }
                    }
                } else {
                    SelectionContainer { Text(item.text, style = MaterialTheme.typography.bodyLarge) }
                }
                Text(
                    formatHistoryTime(item.timestampMs) + " · " + chatStatusLabel(item.status),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor,
                    modifier = Modifier.padding(top = 6.dp)
                )
                if (outgoing && item.status == ChatMessageStatus.PUBLISHED) {
                    item.channelDelivery?.let { distribution ->
                        Text(channelDeliverySummaryText(distribution),
                            style = MaterialTheme.typography.bodySmall, color = contentColor)
                        if (distribution.failedCount > 0) {
                            Text(appString(R.string.channel_delivery_retry_advice),
                                style = MaterialTheme.typography.bodySmall, color = contentColor)
                        }
                    }
                }
                val friendlyIssue = friendlyMessageIssue(item.errorCause)
                if (!friendlyIssue.isNullOrBlank()) {
                    Text(friendlyIssue, style = MaterialTheme.typography.bodySmall, color = contentColor)
                }
                if (outgoing && failed) {
                    TextButton(onClick = { onRetryMessage(item.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(appString(R.string.msg_retry_send)) }
                }
            }
        }
    }
}

private fun deviceCountLabel(count: Int): String {
    return appQuantityString(R.plurals.msg_connected_devices_count, count, count)
}

private fun shareChatMessage(context: android.content.Context, item: ChatMessageEntry) {
    val fileOffer = (
        ChatMessageScopeCodec.decodeFromTransport(item.text)
            as? ChatMessageScopeCodec.DecodedChatPayload.FileOffer
        )?.offer
    val shareBody = buildString {
        append("Qetara")
        append('\n')
        append(
            when (item.scope) {
                ChatMessageScope.DIRECT -> appString(R.string.msg_share_direct_channel)
                ChatMessageScope.GLOBAL_LAN -> appString(R.string.msg_share_wifi_channel)
                ChatMessageScope.DIRECT_CHANNEL -> appString(R.string.msg_share_wifi_direct_channel)
            }
        )
        append('\n')
        append(
            if (item.direction == ChatMessageDirection.OUTGOING) {
                appString(R.string.msg_share_from_you)
            } else {
                appString(R.string.msg_share_sender, item.peerLabel ?: appString(R.string.msg_device))
            }
        )
        append('\n')
        append(appString(R.string.msg_share_time, formatHistoryTime(item.timestampMs)))
        append("\n\n")
        if (fileOffer != null) {
            append(
                if (item.direction == ChatMessageDirection.OUTGOING) {
                    appString(R.string.msg_you_shared)
                } else {
                    appString(R.string.msg_peer_shared, item.peerLabel ?: fileOffer.senderLabel)
                }
            )
            append('\n')
            append(fileOffer.fileName)
            append('\n')
            append(
                if (fileOffer.fileSizeBytes >= 0L) {
                    formatBytes(fileOffer.fileSizeBytes)
                } else {
                    appString(R.string.msg_size_unavailable)
                }
            )
        } else {
            append(item.text)
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareBody)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(Intent.createChooser(intent, appString(R.string.msg_share_from_qetara)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

private fun friendlyMessageIssue(cause: String?): String? {
    if (cause?.contains("cancel", ignoreCase = true) == true) return null
    return com.example.wifidrop.presentation.actionableTransferIssue(cause, appString(R.string.msg_send_failed_hint))
        ?.let(::runtimeFailureText)
}

@Composable
private fun queueStatusColor(status: SendQueueStatus): Color {
    return when (status) {
        SendQueueStatus.RUNNING -> MaterialTheme.colorScheme.primaryContainer
        SendQueueStatus.PAUSED,
        SendQueueStatus.RETRY_WAIT -> MaterialTheme.colorScheme.tertiaryContainer
        SendQueueStatus.SUCCESS -> MaterialTheme.colorScheme.primaryContainer
        SendQueueStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
        SendQueueStatus.QUEUED,
        SendQueueStatus.CANCELED -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
}

@Composable
private fun queueStatusContentColor(status: SendQueueStatus): Color {
    return when (status) {
        SendQueueStatus.RUNNING -> MaterialTheme.colorScheme.onPrimaryContainer
        SendQueueStatus.PAUSED,
        SendQueueStatus.RETRY_WAIT -> MaterialTheme.colorScheme.onTertiaryContainer
        SendQueueStatus.SUCCESS -> MaterialTheme.colorScheme.onPrimaryContainer
        SendQueueStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        SendQueueStatus.QUEUED,
        SendQueueStatus.CANCELED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
