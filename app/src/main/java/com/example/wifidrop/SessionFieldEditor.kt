package com.example.wifidrop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.wifidrop.presentation.isSessionSyncManualPairingRequired

/** Shared by the guided and advanced connection screens. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SessionFieldEditor(
    state: P2pScreenState,
    hasTarget: Boolean,
    onTokenChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onCopyToken: () -> Unit,
    onPasteToken: () -> Unit,
    onDiscard: () -> Unit,
    onApply: () -> Unit
) {
    val focus = LocalFocusManager.current
    val fields = state.sessionFields
    val edited = state.credentialDraft != null
    val manual = isSessionSyncManualPairingRequired(state.tokenSyncStatus)
    val help = when {
        state.transferBusy -> R.string.session_wait_transfer
        manual && fields.complete -> R.string.session_check_pair
        manual -> R.string.session_edit_requirements
        edited -> R.string.session_edits_only
        else -> R.string.conn_matching_credentials_hint
    }
    Text(stringResource(help), style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    OutlinedTextField(
        value = fields.token, onValueChange = onTokenChange, readOnly = !state.canChangeSession,
        label = { Text(stringResource(R.string.conn_session_code)) }, singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii,
            autoCorrectEnabled = false, imeAction = ImeAction.Next
        ),
        modifier = Modifier.fillMaxWidth()
    )
    P2pSessionPinField(state = state, onValueChange = onPinChange, modifier = Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (fields.token.isNotEmpty()) TextButton(onClick = onCopyToken) { Text(stringResource(R.string.conn_copy_code)) }
        TextButton(onClick = { focus.clearFocus(); onPasteToken() }, enabled = state.canChangeSession) { Text(stringResource(R.string.conn_paste_code)) }
    }
    if ((edited || hasTarget) && !state.sessionExpired) {
        if (hasTarget && fields.complete) {
            val direct = state.activeConnectionMode == ConnectionMode.WIFI_DIRECT
            val ip = if (direct) state.directTargetIp else state.resolvedTargetIp
            val label = if (direct) state.directTargetLabel else state.resolvedTargetLabel
            if (!ip.isNullOrBlank()) {
                Text(
                    text = if (label.isNullOrBlank() || label == ip) ip else "$label · $ip",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
        }
        Button(
            onClick = { focus.clearFocus(); onApply() },
            enabled = fields.complete && state.canChangeSession,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(stringResource(if (hasTarget) R.string.conn_use_session else R.string.session_save_changes))
        }
    }
    if (edited) TextButton(onClick = { focus.clearFocus(); onDiscard() }) {
        Text(stringResource(R.string.session_discard_changes))
    }
}
