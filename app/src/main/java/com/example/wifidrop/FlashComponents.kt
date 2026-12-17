package com.example.wifidrop

import com.example.wifidrop.protocol.limitedUtf16

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashText as FlashTextAttachment

internal const val FLASH_NAME_MAX_UNITS = 60

/** Keep the saved label identical to what the Flash service can actually announce. */
internal fun normalizedFlashLabel(value: String): String? =
    value.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
        .trim().replace(Regex("\\s+"), " ").limitedUtf16(FLASH_NAME_MAX_UNITS).trimEnd().takeIf { it.isNotBlank() }

@Composable
internal fun FlashNameDialog(label: String, fallback: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var editor by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(label, TextRange(0, label.length)))
    }
    val name = remember(editor.text) { normalizedFlashLabel(editor.text) }
    var editTooLong by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    QetaraAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.flash_change_name), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = editor, onValueChange = {
                        editTooLong = it.text.length > FLASH_NAME_MAX_UNITS
                        if (!editTooLong) editor = it
                    },
                    label = { Text(stringResource(R.string.flash_visible_name)) },
                    singleLine = true, isError = name == null || editTooLong,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { name?.let(onSave) }),
                    supportingText = { Text(stringResource(if (editTooLong) R.string.shell_name_too_long else R.string.flash_name_hint)) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus), shape = RoundedCornerShape(16.dp)
                )
                if (editor.text.length >= FLASH_NAME_MAX_UNITS - 10 || editTooLong) {
                    Text("${editor.text.length}/$FLASH_NAME_MAX_UNITS", style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.End))
                }
                if (editor.text != fallback) {
                    TextButton(onClick = {
                        editTooLong = false
                        editor = TextFieldValue(fallback, TextRange(0, fallback.length))
                    },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.flash_restore_name))
                    }
                }
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = {
            Button(onClick = { name?.let(onSave) }, enabled = name != null, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_save_name))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_cancel))
            }
        }
    )
}

/** Presentation only: activation, discovery and exact-batch approval remain in the service. */
@Composable
internal fun FlashIntroduction(
    label: String,
    onEditName: () -> Unit,
    onActivate: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = RoundedCornerShape(20.dp)
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.padding(16.dp).size(32.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.flash_intro_title), style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.flash_intro_description),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlashCard {
            FlashIntroStep("1", stringResource(R.string.flash_intro_step_activate))
            FlashIntroStep("2", stringResource(R.string.flash_intro_step_choose))
            FlashIntroStep("3", stringResource(R.string.flash_intro_step_verify))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.flash_this_device), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            TextButton(onClick = onEditName, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_change_name))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onActivate, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.flash_activate), textAlign = TextAlign.Center) }
            Text(stringResource(R.string.flash_available_duration), modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FlashTextComposer(
    draft: String,
    readCurrentDraft: () -> String,
    selectedPeer: FlashPeer?,
    busy: Boolean,
    sendingText: Boolean,
    importing: Boolean,
    selectedFileCount: Int,
    compact: Boolean,
    onDraftChange: (String) -> Unit,
    onPaste: () -> String?,
    onChoosePeer: () -> Unit,
    onChooseFiles: () -> Unit,
    onReviewFiles: () -> Unit,
    onCancelImport: () -> Unit,
    onSend: () -> Unit,
    onSendFiles: () -> Unit,
    selectedFileSize: String = "",
    editorFocus: FocusRequester = remember { FocusRequester() }
) {
    var editing by remember { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    var inputError by remember { mutableStateOf<FlashText?>(null) }
    LaunchedEffect(draft) {
        // Edits publish synchronously, but their collected echo can lag behind the editor.
        // Read and reconcile on Main without suspending between them.
        val reconciled = reconcileFlashTextDraft(editing, draft, readCurrentDraft())
        if (reconciled !== editing) {
            editing = reconciled
            inputError = null
        }
    }
    val draftValidation = flashTextValidationError(draft)
    val validation = inputError ?: draftValidation
    val hasText = draft.isNotBlank()
    val hasFiles = selectedFileCount > 0 && !importing
    val canSend = !busy && selectedPeer != null
    Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
      // In landscape the IME can leave less space than the editor and its actions need.
      Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onChoosePeer, enabled = !busy,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.textButtonColors(
                containerColor = if (selectedPeer != null) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (selectedPeer != null) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
            Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(selectedPeer?.let { stringResource(R.string.flash_text_to_device, it.label) }
                    ?: stringResource(R.string.flash_choose_receiver), textAlign = TextAlign.Start,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (selectedPeer != null) Text(selectedPeer.destinationAddress(),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selectedPeer != null) Text(stringResource(R.string.flash_change_short), style = MaterialTheme.typography.labelMedium)
        }
        OutlinedTextField(
            value = editing,
            onValueChange = { candidate ->
                val change = acceptFlashTextEdit(editing, candidate)
                inputError = change.errorText
                if (change.errorText == null) {
                    editing = change.value
                    onDraftChange(change.value.text)
                }
            },
            label = { Text(stringResource(R.string.flash_text_placeholder)) },
            modifier = Modifier.fillMaxWidth().focusRequester(editorFocus),
            shape = RoundedCornerShape(16.dp),
            minLines = 1,
            maxLines = if (compact) 2 else 3,
            isError = validation != null,
            supportingText = if (validation != null) ({ Text(validation.localized()) }) else null
        )
        if (importing) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.flash_preparing_files), Modifier.weight(1f).padding(start = 8.dp),
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onCancelImport, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.flash_cancel)) }
            }
        } else if (selectedFileCount > 0) {
            TextButton(onClick = onReviewFiles, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(pluralStringResource(R.plurals.flash_files_attached, selectedFileCount, selectedFileCount),
                        textAlign = TextAlign.Start)
                    if (selectedFileSize.isNotEmpty()) Text(selectedFileSize,
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.flash_review), style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            // File preparation is independent of choosing a destination or starting a request.
            val showLabels = !compact && !hasFiles && !hasText && !sendingText && !importing
            FlashComposerTool(Icons.Rounded.AttachFile, stringResource(R.string.flash_attach_files),
                showLabels, enabled = !busy, onClick = onChooseFiles)
            FlashComposerTool(Icons.Rounded.ContentPaste, stringResource(R.string.flash_paste), showLabels) {
                onPaste()?.let { pasted ->
                    val change = pasteFlashText(editing, pasted)
                    inputError = change.errorText
                    if (change.errorText == null) {
                        editing = change.value
                        onDraftChange(change.value.text)
                    }
                }
            }
            if (hasFiles) {
                Button(onClick = onSendFiles, enabled = canSend,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(pluralStringResource(R.plurals.flash_send_files, selectedFileCount, selectedFileCount),
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            } else if (hasText || sendingText) {
                Button(onClick = { inputError = null; onSend() },
                    enabled = canSend && hasText && draftValidation == null,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(if (sendingText) stringResource(R.string.flash_sending_text) else stringResource(R.string.flash_send_text),
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
            }
        }
        if (hasFiles && (hasText || sendingText)) {
            OutlinedButton(onClick = { inputError = null; onSend() },
                enabled = canSend && hasText && draftValidation == null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (sendingText) stringResource(R.string.flash_sending_text) else stringResource(R.string.flash_send_text),
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
        if (!compact && (hasText || hasFiles)) {
            Text(stringResource(if (hasText && hasFiles) R.string.flash_text_files_separate
                else R.string.flash_each_send_confirmation), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
}

@Composable
private fun FlashComposerTool(
    icon: ImageVector, label: String, showLabel: Boolean, enabled: Boolean = true, onClick: () -> Unit
) {
    if (showLabel) {
        TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(label)
        }
    } else {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(icon, contentDescription = label)
        }
    }
}

internal data class FlashTextEdit(val value: TextFieldValue, val errorText: FlashText?) {
    val error: String? get() = errorText?.resolve()
}

/** Only the current model value may replace local text; its echoes preserve IME and selection. */
internal fun reconcileFlashTextDraft(
    editing: TextFieldValue,
    observedDraft: String,
    currentDraft: String
): TextFieldValue = if (observedDraft != currentDraft || currentDraft == editing.text) editing
    else TextFieldValue(currentDraft, TextRange(currentDraft.length))

/** Keep validation copy unresolved so retained draft errors follow the current language. */
internal fun flashTextValidationError(text: String, preserveDraft: Boolean = false): FlashText? =
    when (FlashTextAttachment.validationCode(text)) {
        "text_too_large" -> flashText(if (preserveDraft) R.string.flash_text_too_large_unchanged
            else R.string.flash_text_error_too_large)
        "text_invalid_unicode" -> flashText(if (preserveDraft) R.string.flash_text_invalid_unicode_unchanged
            else R.string.flash_text_error_invalid_unicode)
        else -> null
    }

/** Reject the whole edit before retaining it; neither the old text nor selection is changed. */
internal fun acceptFlashTextEdit(current: TextFieldValue, candidate: TextFieldValue): FlashTextEdit {
    val error = flashTextValidationError(candidate.text, preserveDraft = true)
    return if (error == null) FlashTextEdit(candidate, null) else FlashTextEdit(current, error)
}

internal fun pasteFlashText(current: TextFieldValue, pasted: String): FlashTextEdit {
    // Validate the clipboard fragment before concatenating, bounding the temporary candidate too.
    flashTextValidationError(pasted, preserveDraft = true)?.let { return FlashTextEdit(current, it) }
    val start = current.selection.min
    val candidate = current.text.replaceRange(start, current.selection.max, pasted)
    return acceptFlashTextEdit(current, TextFieldValue(candidate, TextRange(start + pasted.length)))
}

@Composable
private fun FlashIntroStep(number: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(10.dp)) {
            Text(number, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelLarge)
        }
        Text(text, modifier = Modifier.weight(1f).padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun FlashSessionDetails(
    deviceLabel: String,
    remaining: String,
    addresses: List<String>,
    vpnActive: Boolean,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    notificationsAllowed: Boolean,
    onAllowNotifications: () -> Unit
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(deviceLabel, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.flash_time_remaining, remaining), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.flash_this_device_address), style = MaterialTheme.typography.labelLarge)
        Text(addresses.ifEmpty { listOf(stringResource(R.string.flash_unavailable)) }.joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge)
        if (vpnActive) Text(stringResource(R.string.lan_vpn_help), style = MaterialTheme.typography.bodyMedium)
        Column {
            PreferenceToggleRow(
                title = stringResource(R.string.flash_keep_screen_on),
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange
            )
            Text(stringResource(R.string.flash_keep_screen_help), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(R.string.flash_session_help), style = MaterialTheme.typography.bodyMedium)
        if (!notificationsAllowed) {
            Text(stringResource(R.string.flash_notifications_description), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onAllowNotifications, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.flash_allow_notifications))
            }
        }
    }
}

@Composable
internal fun FlashPeerChoice(peer: FlashPeer, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Surface(modifier = Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled,
        role = Role.RadioButton, onClick = onSelect), shape = RoundedCornerShape(16.dp),
        color = container, contentColor = content,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null, enabled = enabled,
                modifier = Modifier.clearAndSetSemantics {})
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(peer.label, style = MaterialTheme.typography.titleSmall)
                Text(if (selected) stringResource(R.string.flash_selected_address, peer.destinationAddress()) else peer.destinationAddress(), style = MaterialTheme.typography.bodySmall,
                    color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun FlashCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun FlashFileSummary(name: String, size: String, modifier: Modifier = Modifier, showFullName: Boolean = false) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp).size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                maxLines = if (showFullName) Int.MAX_VALUE else 2,
                overflow = if (showFullName) TextOverflow.Clip else TextOverflow.Ellipsis)
            Text(size, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
