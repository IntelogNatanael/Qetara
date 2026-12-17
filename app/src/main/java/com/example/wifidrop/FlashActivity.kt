package com.example.wifidrop

import android.Manifest
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextAlign
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashSearchPhase
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.example.wifidrop.protocol.flash.FlashApproval
import com.example.wifidrop.protocol.flash.FLASH_TEXT_MAX_BYTES
import com.example.wifidrop.protocol.flash.FlashText as FlashTextAttachment
import kotlinx.coroutines.*
import java.util.Locale

class FlashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val isDarkTheme = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        setContent {
            val baseDensity = LocalDensity.current
            val readingScale = remember { UxPreferencesStore.load(this).fontScale.coerceIn(0.85f, 1.25f) }
            QetaraTheme {
                CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * readingScale)) {
                    ProvidePrivateClipboard {
                        FlashScreen(this, onBack = ::finish)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FlashScreen(activity: FlashActivity, onBack: () -> Unit) {
    val state by FlashAndroidRuntime.state.collectAsState()
    val listState = rememberLazyListState()
    var previousPhase by remember { mutableStateOf(state.phase) }
    LaunchedEffect(state.phase) {
        if (previousPhase != state.phase) {
            previousPhase = state.phase
            listState.scrollToItem(0)
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val defaultName = remember { normalizedFlashLabel(Build.MODEL) ?: "Android" }
    var label by remember { mutableStateOf(UxPreferencesStore.flashLabel(activity, defaultName)) }
    var manualAddress by rememberSaveable(state.engine?.localId) {
        mutableStateOf(state.engine?.search?.address.orEmpty())
    }
    var manualExpanded by rememberSaveable { mutableStateOf(false) }
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    var reviewingFiles by rememberSaveable { mutableStateOf(false) }
    var viewingTextId by rememberSaveable { mutableStateOf<String?>(null) }
    var editName by rememberSaveable { mutableStateOf(false) }
    var choosingPeer by rememberSaveable { mutableStateOf(false) }
    var missingReply by remember { mutableStateOf<FlashPeer?>(null) }
    var showStopConfirmation by rememberSaveable { mutableStateOf(false) }
    var showSessionDetails by rememberSaveable { mutableStateOf(false) }
    // An opt-in belongs to the visible Flash activity and this activation only.
    // A saved Boolean alone could leak into a new activation after process recreation.
    val activationId = state.engine?.takeIf { state.active && it.expiresAtMs > now }?.localId?.takeIf { it.isNotBlank() }
    var screenOnFor by rememberSaveable(activationId) { mutableStateOf<String?>(null) }
    val keepScreenOn = activationId != null && screenOnFor == activationId
    var notice by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val copy = rememberDownloadCopyActions(snackbar)
    var notificationsAllowed by remember {
        mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    LaunchedEffect(Unit) { while (isActive) { delay(1_000); now = System.currentTimeMillis() } }
    val chooseFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) FlashForegroundService.chooseFiles(uris)
    }
    fun pickFiles() {
        notice = null
        runCatching { chooseFiles.launch(arrayOf("*/*")) }
            .onFailure { notice = R.string.external_picker_unavailable }
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        notificationsAllowed = allowed
        if (!allowed) notice = R.string.flash_notifications_denied
    }
    val selectedPeer = resolveSelectedFlashPeer(state.selectedPeer, state.engine?.peers.orEmpty(), now)
    val editorFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var replyTarget by remember(state.engine?.localId) { mutableStateOf<FlashPeer?>(null) }
    var searching by remember(state.engine?.localId) { mutableStateOf(false) }
    BackHandler(enabled = searching) { searching = false }
    val operations = state.engine?.operations.orEmpty()
    val busy = state.importing || state.sendingText || operations.isNotEmpty()
    val selectedBytes = remember(state.selectedFiles) { state.selectedFiles.sumOf { it.length() } }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val status = state.statusText.localized()
    LaunchedEffect(state.statusText) {
        // A clipboard/save acknowledgement must never cover a newer transfer status or error.
        notice = null
    }
    val showStatus = status.isNotBlank() &&
        !(state.phase == FlashAndroidPhase.OFF && state.statusText.resourceId == R.string.flash_off)
    val approval = state.engine?.approvals.orEmpty().firstOrNull { it.expiresAtMs > now }
    if (approval != null && state.active) {
        key(approval.requestId) {
            FlashApprovalDialog(approval, now,
                onAnswer = { accepted -> FlashForegroundService.approve(approval.requestId, accepted) })
        }
    }

    // The service also owns pending outgoing work. Prepared files protect the interval
    // between two operations without inventing another transfer state in the UI.
    val confirmBeforeStopping = busy || approval != null || state.selectedFiles.isNotEmpty() || state.textDraft.isNotBlank()
    LaunchedEffect(state.active, approval?.requestId) {
        if (!state.active || approval != null) showStopConfirmation = false
        if (!state.active) {
            choosingPeer = false
            manualExpanded = false
            manualAddress = ""
            reviewingFiles = false
            showSessionDetails = false
        }
    }
    if (showStopConfirmation && state.active && approval == null) {
        QetaraAlertDialog(
            onDismissRequest = { showStopConfirmation = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.flash_stop_question)) },
            text = {
                Text(stringResource(R.string.flash_stop_description),
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirmation = false
                    FlashForegroundService.deactivate()
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_stop)) }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmation = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.flash_keep_running))
                }
            }
        )
    }

    val livePeers = state.engine?.peers.orEmpty().filter { it.expiresAtMs > now }
    LaunchedEffect(choosingPeer) { if (!choosingPeer) missingReply = null }
    val draftTarget = state.draftDestination
    var pendingDestination by remember(state.engine?.localId, draftTarget?.id, draftTarget?.address, draftTarget?.port) {
        mutableStateOf<FlashPeer?>(null)
    }
    LaunchedEffect(replyTarget, selectedPeer, pendingDestination, approval, searching) {
        val reply = replyTarget ?: return@LaunchedEffect
        if (pendingDestination != null || approval != null || searching) return@LaunchedEffect
        if (reply.sameDestination(selectedPeer) && state.active) {
            // Let the selection dialog release window focus before opening the editor.
            withFrameNanos { }
            editorFocus.requestFocus()
            keyboard?.show()
        }
        replyTarget = null
    }
    fun selectDestination(peer: FlashPeer) {
        choosingPeer = false
        manualExpanded = false
        notice = null
        if (state.needsDestinationConfirmation(peer)) pendingDestination = peer
        else FlashForegroundService.selectPeer(peer)
    }

    val pending = pendingDestination
    if (state.active && pending != null && draftTarget != null && approval == null) {
        val live = resolveSelectedFlashPeer(pending, livePeers, now)
        val newSession = draftTarget.id != pending.id && draftTarget.address == pending.address && draftTarget.port == pending.port
        QetaraAlertDialog(
            onDismissRequest = { pendingDestination = null; replyTarget = null },
            title = {
                Text(stringResource(if (newSession) R.string.flash_new_session else R.string.flash_confirm_destination))
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (newSession) {
                        Text(stringResource(R.string.flash_move_to_new_session))
                    } else {
                        Column {
                            Text(stringResource(R.string.flash_prepared_for, draftTarget.label))
                            Text(draftTarget.destinationAddress(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    val destination = live ?: pending
                    Column {
                        Text(stringResource(R.string.flash_text_to_device, destination.label),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(destination.destinationAddress(), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (live == null) Text(stringResource(R.string.flash_picker_offline), color = MaterialTheme.colorScheme.error)
                    else Text(stringResource(R.string.flash_move_prepared))
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && live != null, onClick = {
                    FlashForegroundService.selectPeer(pending, confirmedFrom = draftTarget)
                    pendingDestination = null
                }) { Text(stringResource(if (newSession) R.string.flash_use_new_session else R.string.flash_confirm_change)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDestination = null; replyTarget = null }) { Text(stringResource(R.string.flash_cancel)) }
            }
        )
    }
    if (showSessionDetails && state.active && approval == null) {
        QetaraAlertDialog(
            onDismissRequest = { showSessionDetails = false },
            title = { Text(stringResource(R.string.flash_active_title)) },
            text = {
                FlashSessionDetails(
                    deviceLabel = state.deviceLabel,
                    remaining = flashRemaining(state.engine?.expiresAtMs ?: now, now),
                    addresses = state.localAddresses,
                    vpnActive = state.vpnActive,
                    keepScreenOn = keepScreenOn,
                    onKeepScreenOnChange = { enabled -> screenOnFor = if (enabled) activationId else null },
                    notificationsAllowed = notificationsAllowed,
                    onAllowNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showSessionDetails = false }) { Text(stringResource(R.string.flash_close)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSessionDetails = false
                    if (confirmBeforeStopping) showStopConfirmation = true
                    else FlashForegroundService.deactivate()
                }) { Text(stringResource(R.string.flash_stop)) }
            }
        )
    }

    if (editName && state.phase == FlashAndroidPhase.OFF) {
        FlashNameDialog(label, defaultName, onDismiss = { editName = false }) { chosen ->
            UxPreferencesStore.saveFlashLabel(activity, chosen, defaultName)
            label = chosen
            editName = false
        }
    }

    // Destination selection is an immediate overlay; dismissing it never changes prepared content.
    if (state.active && choosingPeer && approval == null) {
        val search = state.engine?.search
        val checkingAddress = search?.checkingAddress == true
        val scroll = rememberScrollState()
        LaunchedEffect(manualExpanded) { scroll.scrollTo(0) }
        QetaraAlertDialog(
            onDismissRequest = { choosingPeer = false; manualExpanded = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(if (manualExpanded) R.string.flash_search_by_ip else R.string.flash_receiver)) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (manualExpanded) {
                        FlashAddressSearch(manualAddress, { manualAddress = it }, state, livePeers, busy, ::selectDestination)
                    } else {
                        Text(stringResource(R.string.flash_discovery_description),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { FlashForegroundService.discoverPeers() }, enabled = !busy && !checkingAddress,
                                modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_search_again)) }
                            if (selectedPeer != null) {
                                TextButton(onClick = { choosingPeer = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(stringResource(R.string.flash_keep_device))
                                }
                            }
                        }
                        val replyMissing = missingReply != null && resolveSelectedFlashPeer(missingReply, livePeers, now) == null
                        if (replyMissing || state.selectedPeer != null && selectedPeer == null) {
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer, shape = RoundedCornerShape(12.dp)) {
                                Text(stringResource(if (replyMissing) R.string.flash_picker_offline else R.string.flash_selected_device_unavailable),
                                    modifier = Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (search != null && search.address == null) {
                            val feedback = when (search.phase) {
                                FlashSearchPhase.SEARCHING -> R.string.flash_discovery_requested
                                FlashSearchPhase.NO_REPLY -> R.string.flash_search_no_reply
                                FlashSearchPhase.FAILED -> flashSearchProblem(search.failureCode, byAddress = false)
                                else -> null
                            }
                            if (feedback != null) Text(stringResource(feedback),
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        val peers = livePeers
                        if (peers.isEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp))
                                Text(stringResource(R.string.flash_activate_other_device), style = MaterialTheme.typography.titleSmall)
                                if (!state.vpnActive) Text(stringResource(R.string.flash_check_same_wifi),
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                peers.forEach { peer ->
                                    key(peer.id, peer.address, peer.port) {
                                        FlashPeerChoice(peer, peer.sameDestination(selectedPeer),
                                            enabled = !busy && !(checkingAddress && search?.address == peer.address && search.port == peer.port),
                                            onSelect = { selectDestination(peer) })
                                    }
                                }
                            }
                        }
                        if (state.vpnActive && search?.phase != FlashSearchPhase.FAILED) {
                            Text(stringResource(R.string.lan_vpn_help), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (peers.isEmpty() && !checkingAddress) FlashReceiveHelp(state.localAddresses)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { manualExpanded = !manualExpanded }, enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (manualExpanded) R.string.flash_hide_manual_address else R.string.flash_search_by_ip))
                }
            },
            confirmButton = {
                TextButton(onClick = { choosingPeer = false; manualExpanded = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.flash_close))
                }
            }
        )
    }
    if (state.active && reviewingFiles && approval == null) {
        QetaraAlertDialog(
            onDismissRequest = { reviewingFiles = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.flash_attached_files_title, state.selectedFiles.size)) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (state.selectedFiles.isEmpty()) Text(stringResource(R.string.flash_no_attached_files))
                    state.selectedFiles.forEachIndexed { index, file ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            FlashFileSummary(file.name, android.text.format.Formatter.formatFileSize(activity, file.length()),
                                showFullName = true, modifier = Modifier.weight(1f))
                            IconButton(onClick = { FlashForegroundService.removeFile(file) }, enabled = !busy,
                                modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.flash_remove_file, file.name))
                            }
                        }
                    }
                    Text(stringResource(R.string.flash_text_files_separate),
                        style = MaterialTheme.typography.bodySmall)
                    if (state.selectedFiles.isNotEmpty()) {
                        TextButton(onClick = {
                            FlashForegroundService.clearFiles()
                            reviewingFiles = false
                        }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_remove_all)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { reviewingFiles = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_close)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    reviewingFiles = false
                    pickFiles()
                }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_add_files)) }
            }
        )
    }

    val viewingText = state.results.firstOrNull { it.id == viewingTextId }?.textBody
    if (viewingText != null && approval == null) {
        QetaraAlertDialog(
            onDismissRequest = { viewingTextId = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.flash_text_message)) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    if (notice == R.string.flash_text_copy_failed) {
                        Text(stringResource(R.string.flash_text_copy_failed), color = MaterialTheme.colorScheme.error)
                    }
                    SelectionContainer { Text(viewingText, style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingTextId = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.flash_close))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    runCatching { copySensitiveText(activity, activity.getString(R.string.flash_text_clipboard_label), viewingText) }
                        .onSuccess { notice = R.string.flash_text_copied }
                        .onFailure { notice = R.string.flash_text_copy_failed }
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_copy)) }
            }
        )
    }

    Scaffold(
        modifier = Modifier.imePadding().then(if (keepScreenOn) Modifier.keepScreenOn() else Modifier),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (!imeVisible) TopAppBar(
                title = {
                    Text(if (state.active) stringResource(R.string.flash_session_time, flashRemaining(state.engine?.expiresAtMs ?: now, now))
                        else stringResource(R.string.flash_title), fontWeight = FontWeight.SemiBold,
                        style = if (state.active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                },
                actions = {
                    if (state.active && !searching && state.results.isNotEmpty()) {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Rounded.Search, stringResource(R.string.flash_search_messages))
                        }
                    }
                    if (state.active) TextButton(onClick = { showSessionDetails = true }) {
                        Text(stringResource(R.string.flash_details))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = { IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.flash_back_to_qetara))
                } }
            )
        },
        bottomBar = {
            if (state.active && !searching) {
                FlashTextComposer(
                    editorFocus = editorFocus,
                    draft = state.textDraft,
                    readCurrentDraft = { FlashAndroidRuntime.state.value.textDraft },
                    importing = state.importing,
                    selectedPeer = selectedPeer,
                    selectedFileCount = state.selectedFiles.size,
                    selectedFileSize = android.text.format.Formatter.formatFileSize(activity, selectedBytes),
                    busy = busy || approval != null,
                    sendingText = state.sendingText,
                    compact = imeVisible || LocalDensity.current.fontScale >= 1.5f,
                    onDraftChange = FlashForegroundService::updateTextDraft,
                    onPaste = {
                        // Read the clipboard only in response to this explicit action.
                        val clipboardText = runCatching {
                            activity.getSystemService(ClipboardManager::class.java).primaryClip
                                ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text
                        }.getOrNull()
                        if (clipboardText == null) {
                            notice = R.string.flash_clipboard_empty
                            null
                        } else if (clipboardText.length > FLASH_TEXT_MAX_BYTES) {
                            notice = R.string.flash_text_too_large_unchanged
                            null
                        } else {
                            notice = null
                            clipboardText.toString()
                        }
                    },
                    onChoosePeer = {
                        choosingPeer = true
                        FlashForegroundService.discoverPeers()
                    },
                    onChooseFiles = ::pickFiles,
                    onReviewFiles = { reviewingFiles = true },
                    onCancelImport = FlashForegroundService::cancelImport,
                    onSend = { notice = null; FlashForegroundService.sendText() },
                    onSendFiles = {
                        if (!busy && approval == null && selectedPeer != null && state.selectedFiles.isNotEmpty()) {
                            notice = null
                            FlashForegroundService.send()
                        }
                    }
                )
            }
        }
    ) { padding ->
        val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
        val renderResult: @Composable (FlashAndroidResult, Boolean) -> Unit = { result, inThread ->
            val peer = result.peer
            val reply = state.active && result.kind == FlashResultKind.RECEIVED &&
                peer != null && !peer.sameDestination(selectedPeer) && !busy
            FlashMessage(
                entry = result,
                inThread = inThread,
                onReply = if (reply) ({
                    val live = resolveSelectedFlashPeer(peer, livePeers, System.currentTimeMillis())
                    if (live == null) {
                        missingReply = peer
                        choosingPeer = true
                        FlashForegroundService.discoverPeers()
                    } else {
                        searching = false
                        replyTarget = live
                        selectDestination(live)
                    }
                }) else null,
                onView = { viewingTextId = result.id },
                onCopy = { body ->
                    runCatching {
                        copySensitiveText(activity, activity.getString(R.string.flash_text_clipboard_label), body)
                    }.onSuccess { notice = R.string.flash_text_copied }
                        .onFailure {
                            notice = R.string.flash_text_copy_failed
                            viewingTextId = result.id
                        }
                }
            ) {
                result.file?.takeIf { result.textBody == null }?.let { file ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = {
                            runCatching {
                                ExternalOpenUtils.openRoute(activity, if (file.isFile) file.absolutePath
                                    else result.downloadUri ?: file.absolutePath)
                            }.onFailure {
                                notice = if (it is java.io.FileNotFoundException) R.string.external_file_missing
                                    else R.string.flash_no_app_to_open
                            }
                        }, modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.flash_open)) }
                        TextButton(onClick = { copy.save(file) }, enabled = copy.enabled,
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.download_copy_action))
                        }
                    }
                }
            }
        }
        if (state.active) {
            val feedback = when {
                notice != null -> notice?.let { stringResource(it) }
                state.selectedPeer != null && selectedPeer == null -> stringResource(R.string.flash_selected_device_unavailable)
                state.statusText.resourceId in setOf(R.string.flash_active, R.string.flash_text_received_verified,
                    R.string.flash_received_verified, R.string.flash_delivery_confirmed) -> null
                state.results.firstOrNull()?.let { last ->
                    last.detailText == state.statusText && state.selectedPeer?.sameDestination(last.peer) != false
                } == true -> null
                else -> status.takeIf { it.isNotBlank() }
            }
            Box(content) {
                FlashConversation(
                    state = state, selected = selectedPeer, livePeers = livePeers, busy = busy || approval != null,
                    searching = searching, closeSearch = { searching = false },
                    feedback = feedback, onDismissFeedback = if (notice != null) ({ notice = null }) else null,
                    onSelect = ::selectDestination,
                    onSearch = { notice = null; FlashForegroundService.discoverPeers() },
                    onManual = { manualExpanded = true; choosingPeer = true },
                    result = renderResult,
                    activeWork = {
                        items(operations, key = { "operation:" + it.id }) { operation ->
                            FlashCard {
                                val isText = FlashTextAttachment.isTextFileName(operation.fileName) && operation.totalBytes <= FLASH_TEXT_MAX_BYTES
                                Text(if (operation.outgoing) {
                                    stringResource(if (isText) R.string.flash_sending_text_to else R.string.flash_sending_to,
                                        operation.peer?.label ?: stringResource(R.string.flash_other_device))
                                } else stringResource(if (isText) R.string.flash_receiving_text else R.string.flash_receiving_file),
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                                if (!isText) Text(operation.fileName, style = MaterialTheme.typography.bodyMedium)
                                val progress = state.progress[operation.id]
                                if (progress == null) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                    Text(stringResource(if (state.confirmedOperationId == operation.id) R.string.flash_waiting_other
                                        else R.string.flash_waiting_connection),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    LinearProgressIndicator(progress = {
                                        if (progress.totalBytes > 0) (progress.transferredBytes.toFloat() / progress.totalBytes).coerceIn(0f, 1f) else 0f
                                    }, modifier = Modifier.fillMaxWidth())
                                    Text(stringResource(R.string.flash_progress_bytes,
                                        android.text.format.Formatter.formatFileSize(activity, progress.transferredBytes),
                                        android.text.format.Formatter.formatFileSize(activity, progress.totalBytes)),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { FlashForegroundService.cancel(operation.id) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                                    Text(stringResource(R.string.flash_cancel_transfer), textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                )
            }
            return@Scaffold
        }
        LazyColumn(
            state = listState, modifier = content,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Omit only the initial, redundant OFF label. Errors, expiry and service
            // notices keep their original wording and remain visible in every phase.
            if (showStatus && !state.active) {
                item("status") {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(12.dp)) {
                        Text(status, modifier = Modifier.fillMaxWidth().padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (notice != null && !state.active) item("notice") {
                FlashCard {
                    notice?.let { message ->
                        Text(stringResource(message), modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = { notice = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_got_it)) }
                }
            }
            when (state.phase) {
                FlashAndroidPhase.OFF -> item("introduction") {
                    FlashIntroduction(
                        label = label,
                        onEditName = { editName = true },
                        onActivate = { notice = null; FlashForegroundService.activate(activity, label) }
                    )
                }
                FlashAndroidPhase.STARTING, FlashAndroidPhase.STOPPING -> item("transition") {
                    FlashCard {
                        Text(if (state.phase == FlashAndroidPhase.STARTING) stringResource(R.string.flash_activating_title) else stringResource(R.string.flash_closing_title),
                            style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(if (state.phase == FlashAndroidPhase.STARTING) stringResource(R.string.flash_preparing_session) else stringResource(R.string.flash_closing_session),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                FlashAndroidPhase.ACTIVE -> Unit
            }
            if (state.results.isNotEmpty()) item("results-title") {
                Text(stringResource(R.string.flash_recent_activity), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            }
            items(if (historyExpanded) state.results else state.results.take(3), key = { "result:" + it.id }) { renderResult(it, false) }
            if (state.results.size > 3) item("history-toggle") {
                TextButton(onClick = { historyExpanded = !historyExpanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (historyExpanded) stringResource(R.string.flash_show_less) else stringResource(R.string.flash_view_history, state.results.size))
                }
            }
        }
    }
}

@Composable
private fun FlashAddressSearch(
    address: String,
    change: (String) -> Unit,
    state: FlashAndroidState,
    livePeers: List<FlashPeer>,
    busy: Boolean,
    onSelect: (FlashPeer) -> Unit
) {
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val search = state.engine?.search
    val checking = search?.checkingAddress == true
    val own = state.localAddresses.any { isOwnConnectionAddress(address, it) }
    val valid = isFlashManualAddress(address)
    val canonical = canonicalPeerAddress(address)
    val error = own || address.isNotBlank() && !valid
    val canSearch = !busy && !checking && valid && !own
    val found = search?.result(livePeers)?.takeIf { it.address == canonical && !own }
    val failed = !error && !own && canonical != null && search?.address == canonical &&
        search.phase == FlashSearchPhase.FAILED
    val searchAddress = {
        if (canSearch && canonical != null) {
            // In keyboard mode clearFocus alone can focus the first field in the dialog again.
            // Move past the editor so the result stays visible after a hardware Enter.
            if (!focus.moveFocus(FocusDirection.Next)) focus.clearFocus()
            keyboard?.hide()
            FlashForegroundService.discoverPeers(canonical)
        }
    }
    OutlinedTextField(value = address, onValueChange = { change(it.trim().replace(',', '.')) },
        label = { Text(stringResource(R.string.flash_other_device_ip)) }, singleLine = true,
        isError = error, enabled = !busy && !checking,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { searchAddress() }),
        modifier = Modifier.fillMaxWidth().focusRequester(requester).onAddressEnter(searchAddress),
        shape = RoundedCornerShape(16.dp))
    LaunchedEffect(Unit) {
        if (!busy && !checking && address.isEmpty()) requester.requestFocus()
    }
    if (error || failed) {
        val problem = when {
            own -> R.string.session_own_address
            error -> R.string.flash_error_invalid_address
            else -> flashSearchProblem(search?.failureCode, byAddress = true)
        }
        Text(stringResource(problem), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    if (found != null) {
        Button(onClick = { onSelect(found) }, enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
            Text(stringResource(R.string.flash_choose_address_result, found.label, found.destinationAddress()),
                textAlign = TextAlign.Center)
        }
    }
    OutlinedButton(onClick = searchAddress, enabled = canSearch,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
        Text(stringResource(if (checking) R.string.flash_address_requested else R.string.flash_search_address),
            textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    if (failed && search?.suggestReverseLookup == true && state.localAddresses.isNotEmpty()) {
        key(search) { FlashReceiveHelp(state.localAddresses) }
    } else if (found == null && !failed) {
        Text(stringResource(R.string.flash_manual_address_help),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.vpnActive) Text(stringResource(R.string.lan_vpn_help), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The displayed list comes from the same LAN snapshot as Details. Never persist its visibility. */
@Composable
private fun FlashReceiveHelp(addresses: List<String>) {
    if (addresses.isEmpty()) return
    var visible by remember(addresses) { mutableStateOf(false) }
    TextButton(onClick = { visible = !visible }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(if (visible) R.string.flash_hide_my_ip else R.string.flash_show_my_ip))
    }
    if (visible) {
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.flash_receive_instead),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            addresses.forEach { address ->
                Text(address, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun FlashApprovalDialog(approval: FlashApproval, nowMs: Long, onAnswer: (Boolean) -> Unit) {
    val scroll = key(approval.requestId) { rememberScrollState() }
    val filesScroll = key(approval.requestId) { rememberScrollState() }
    val fileCount = approval.files.size
    val isBatch = fileCount > 1
    val verificationDescription = stringResource(R.string.flash_verification_description,
        approval.verificationCode.toCharArray().joinToString(" "))
    val isText = !isBatch && FlashTextAttachment.isTextFileName(approval.fileName) && approval.totalBytes <= FLASH_TEXT_MAX_BYTES
    QetaraAlertDialog(
        onDismissRequest = { onAnswer(false) },
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(if (approval.outgoing) stringResource(R.string.flash_verify_before_sending) else stringResource(R.string.flash_verify_before_receiving), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(if (isText) 10.dp else 16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.flash_device_label, approval.peer.label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(approval.peer.destinationAddress(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isText) {
                    Text(stringResource(R.string.flash_text_with_size, flashFileSize(approval.totalBytes)),
                        style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                } else Surface(color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(pluralStringResource(R.plurals.flash_approval_files_total, fileCount, fileCount, flashFileSize(approval.totalBytes)),
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() })
                        SelectionContainer {
                            Column(Modifier.fillMaxWidth().heightIn(max = 144.dp).verticalScroll(filesScroll),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                approval.files.forEach { file ->
                                    Text(stringResource(R.string.flash_file_with_size, file.fileName, flashFileSize(file.totalBytes)),
                                        style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                Text(stringResource(R.string.flash_compare_groups), style = MaterialTheme.typography.bodyMedium)
                Surface(color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = RoundedCornerShape(16.dp)) {
                    Text(approval.verificationCode, fontFamily = FontFamily.Monospace,
                        style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
                        fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 34.sp, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(16.dp).semantics { contentDescription = verificationDescription })
                }
                if (isBatch) Text(pluralStringResource(R.plurals.flash_batch_approval_scope, fileCount, fileCount),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                if (isText) Text(stringResource(R.string.flash_text_confirm_each_send), style = MaterialTheme.typography.bodyMedium)
                Text(if (isText) stringResource(R.string.flash_reject_unknown_text)
                    else if (isBatch) stringResource(R.string.flash_reject_unknown_batch)
                    else stringResource(R.string.flash_reject_unknown_file), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.flash_request_remaining, flashRemaining(approval.expiresAtMs, nowMs)), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            // Keep both choices in one measured column: a wrapped confirmation must never
            // overlap Reject when the dialog's action flow lays out larger text.
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAnswer(true) }, enabled = approval.expiresAtMs > nowMs,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(if (isBatch) {
                        if (approval.outgoing) pluralStringResource(R.plurals.flash_matches_send_files, fileCount, fileCount) else pluralStringResource(R.plurals.flash_matches_receive_files, fileCount, fileCount)
                    } else if (approval.outgoing) stringResource(R.string.flash_matches_send)
                        else stringResource(if (isText) R.string.flash_matches_receive_text else R.string.flash_matches_receive),
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                TextButton(onClick = { onAnswer(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.flash_reject))
                }
            }
        }
    )
}

private fun flashRemaining(expiresAtMs: Long, nowMs: Long): String {
    val seconds = ((expiresAtMs - nowMs).coerceAtLeast(0L) + 999) / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

@Composable
private fun flashFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> stringResource(R.string.flash_size_gb, bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> stringResource(R.string.flash_size_mb, bytes / (1024.0 * 1024))
    bytes >= 1024 -> stringResource(R.string.flash_size_kb, bytes / 1024.0)
    else -> pluralStringResource(R.plurals.flash_size_bytes, bytes.toInt(), bytes)
}
