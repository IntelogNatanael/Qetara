package com.example.wifidrop

import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifidrop.protocol.flash.FLASH_PORT
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashSearch
import com.example.wifidrop.protocol.flash.FlashSearchPhase
import java.util.Date
import kotlinx.coroutines.launch

@Composable
internal fun FlashPeer.destinationAddress(): String = if (port == FLASH_PORT) address
    else stringResource(R.string.flash_different_port, address, port)

// The number in "View all" counts all other results, not matches for this query.
// Extending the search to other devices must remain an explicit action.
internal fun flashScopeText(
    target: FlashPeer, showAll: Boolean, query: String, others: Int, arrival: FlashPeer?
): FlashText = when {
    showAll -> flashText(R.string.flash_only_peer, target.label)
    query.isNotBlank() -> flashText(R.string.flash_search_all_chats)
    arrival != null -> flashText(R.string.flash_other_arrival, arrival.label)
    else -> flashText(R.string.flash_other_results, others)
}

/** Results are stored newest first. In the reversed list the newest one sits just above the editor. */
@Composable
internal fun FlashConversation(
    state: FlashAndroidState,
    selected: FlashPeer?,
    livePeers: List<FlashPeer>,
    busy: Boolean,
    searching: Boolean,
    closeSearch: () -> Unit,
    feedback: String?,
    onDismissFeedback: (() -> Unit)?,
    onSelect: (FlashPeer) -> Unit,
    onSearch: () -> Unit,
    onManual: () -> Unit,
    activeWork: LazyListScope.() -> Unit,
    result: @Composable (FlashAndroidResult, Boolean) -> Unit
) {
    val target = state.selectedPeer
    var showAll by remember(target?.id, target?.address, target?.port) { mutableStateOf(false) }
    val thread = remember(state.results, target) { state.results.forDestination(target) }
    val others = state.results.size - thread.size
    val source = if (showAll) state.results else thread
    var query by remember(searching) { mutableStateOf("") }
    val visible = remember(source, query) { source.matchingFlashResults(query) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val awayFromLatest by remember { derivedStateOf { list.canScrollBackward } }
    val operation = state.engine?.operations?.firstOrNull()?.id
    val newest = visible.firstOrNull()?.id
    var lastRead by remember(target?.id, target?.address, target?.port, showAll) { mutableStateOf(newest) }
    LaunchedEffect(target?.id, target?.address, target?.port, showAll, query) {
        list.scrollToItem(0)
    }
    // Capture the position before the keyed list lays out a new result. Follow the live end
    // only when already there. A reader looking at older items keeps their anchor.
    val followLatest = remember(newest, operation) {
        !list.canScrollBackward && !list.isScrollInProgress
    }
    LaunchedEffect(newest, operation) {
        if (followLatest && !list.isScrollInProgress) list.scrollToItem(0)
    }
    LaunchedEffect(newest, awayFromLatest) {
        if (!awayFromLatest) lastRead = newest
    }
    Column(Modifier.fillMaxSize()) {
        if (searching) {
            val searchFocus = remember { FocusRequester() }
            val focus = LocalFocusManager.current
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(200) }, singleLine = true,
                label = { Text(stringResource(R.string.flash_search_messages)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    IconButton(onClick = { focus.clearFocus(); closeSearch() }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.flash_close))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).focusRequester(searchFocus),
                shape = RoundedCornerShape(16.dp)
            )
            LaunchedEffect(searchFocus) { searchFocus.requestFocus() }
        }
        if (target != null && (others > 0 || showAll)) {
            val other = state.results.firstOrNull()?.takeIf { it.kind == FlashResultKind.RECEIVED && it !in thread }?.peer
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(flashScopeText(target, showAll, query, others, other).localized(),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        Column(Modifier.weight(1f)) {
            LazyColumn(
                state = list,
                reverseLayout = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp, if (visible.isEmpty()) Alignment.CenterVertically else Alignment.Bottom),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                activeWork()
                if (operation == null && feedback != null && onDismissFeedback == null) item("feedback") {
                    Text(feedback, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(visible, key = { "result:" + it.id }) { result(it, !showAll && selected != null) }
                if (visible.isEmpty() && operation == null) item("start") {
                    if (searching) {
                        Text(stringResource(R.string.flash_no_match), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    } else if (selected == null) {
                        FlashStartConversation(livePeers, state.vpnActive, state.engine?.search, busy, onSelect, onSearch, onManual)
                    } else if (state.selectedFiles.isEmpty() && state.textDraft.isEmpty()) {
                        Text(stringResource(R.string.flash_empty_chat), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            // Acknowledgements for actions on an older message must not scroll out of view
            // or cover another action. Transfer progress stays in the timeline.
            if (feedback != null && onDismissFeedback != null) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(feedback, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    IconButton(onClick = onDismissFeedback) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.flash_got_it))
                    }
                }
            }
            if (awayFromLatest && visible.isNotEmpty()) {
                val label = when {
                    operation != null -> R.string.flash_jump_to_transfer
                    newest != lastRead -> when (visible.first().kind) {
                        FlashResultKind.FAILED, FlashResultKind.CANCELLED -> R.string.flash_view_result
                        else -> if (visible.first().isTextMessage) R.string.flash_new_activity else R.string.flash_new_file
                    }
                    else -> null
                }
                val jump: () -> Unit = { scope.launch { list.animateScrollToItem(0) } }
                // Reserve the action’s touch target outside the list so no bubble or copy control is obscured.
                val position = Modifier.align(Alignment.End).padding(horizontal = 12.dp)
                if (label != null) {
                    FilledTonalButton(onClick = jump, modifier = position.heightIn(min = 48.dp)) {
                        Text(stringResource(label), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                    }
                } else {
                    FilledTonalIconButton(onClick = jump, modifier = position.size(48.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.flash_latest))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashStartConversation(
    peers: List<FlashPeer>, vpn: Boolean, search: FlashSearch?, busy: Boolean, onSelect: (FlashPeer) -> Unit,
    onSearch: () -> Unit, onManual: () -> Unit
) {
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (peers.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Rounded.Devices, contentDescription = null,
                    modifier = Modifier.padding(12.dp).size(28.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(stringResource(if (peers.isEmpty()) R.string.flash_activate_other_device else R.string.flash_nearby),
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        if (peers.isEmpty()) {
            Text(stringResource(if (vpn) R.string.lan_vpn_help else R.string.flash_check_same_wifi),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (search != null && search.address == null) {
            val feedback = when (search.phase) {
                FlashSearchPhase.SEARCHING -> R.string.flash_discovery_requested
                FlashSearchPhase.NO_REPLY -> R.string.flash_search_no_reply
                FlashSearchPhase.FAILED -> flashSearchProblem(search.failureCode, byAddress = false)
                else -> null
            }
            if (feedback != null) Text(stringResource(feedback), style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        // Keep the first choices one tap away. The full picker is available above the editor.
        peers.take(3).forEach { peer ->
            key(peer.id, peer.address, peer.port) {
                FlashPeerChoice(peer, selected = false, enabled = !busy, onSelect = { onSelect(peer) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSearch, enabled = !busy && search?.checkingAddress != true, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_search_again))
            }
            TextButton(onClick = onManual, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_search_by_ip))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlashMessage(
    entry: FlashAndroidResult,
    inThread: Boolean,
    onReply: (() -> Unit)?,
    onView: () -> Unit,
    onCopy: (String) -> Unit,
    fileActions: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sent = entry.outgoing
    val issue = entry.confirmationIssue || entry.kind == FlashResultKind.FAILED || entry.kind == FlashResultKind.CANCELLED
    val context = LocalContext.current
    val time = remember(context, entry.occurredAtMs) {
        DateFormat.getTimeFormat(context).format(Date(entry.occurredAtMs))
    }
    val title = when (entry.kind) {
        FlashResultKind.DELIVERED -> R.string.flash_short_delivered
        FlashResultKind.RECEIVED -> R.string.flash_short_received
        FlashResultKind.CANCELLED -> R.string.flash_cancelled_title
        FlashResultKind.FAILED -> if (entry.confirmationIssue) R.string.flash_not_delivered else R.string.flash_failed_title
    }
    val body = entry.textBody
    var expandable by remember(entry.id) { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = if (sent) Alignment.CenterEnd else Alignment.CenterStart) {
        Surface(
            modifier = Modifier.widthIn(max = minOf(maxWidth * 0.92f, 480.dp)),
            shape = RoundedCornerShape(16.dp, 16.dp, if (sent) 4.dp else 16.dp, if (sent) 16.dp else 4.dp),
            color = if (sent) colors.primaryContainer else colors.surface,
            contentColor = if (sent) colors.onPrimaryContainer else colors.onSurface
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!inThread) entry.peer?.let { peer ->
                    Text(stringResource(if (sent) R.string.flash_to_peer else R.string.flash_conversation_from, peer.label),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(peer.destinationAddress(), style = MaterialTheme.typography.labelSmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (body != null) {
                            Text(body, maxLines = 3, style = MaterialTheme.typography.bodyLarge,
                                overflow = TextOverflow.Ellipsis, onTextLayout = { expandable = it.hasVisualOverflow })
                        } else {
                            Text(entry.labelText.localized(), style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium)
                        }
                        Text(time + " · " + stringResource(title), style = MaterialTheme.typography.labelSmall)
                    }
                    if (body != null) IconButton(onClick = { onCopy(body) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.ContentCopy, stringResource(R.string.flash_copy), Modifier.size(19.dp))
                    }
                }
                if (issue || !entry.isTextMessage) {
                    Text(entry.detailText.localized(), style = MaterialTheme.typography.bodySmall,
                        color = if (entry.kind == FlashResultKind.FAILED) colors.error else LocalContentColor.current)
                }
                if (expandable || onReply != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (expandable) TextButton(onClick = onView, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.flash_view_text))
                    }
                    if (onReply != null) {
                        TextButton(onClick = onReply, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.flash_reply))
                        }
                    }
                }
                fileActions()
            }
        }
    }
}
