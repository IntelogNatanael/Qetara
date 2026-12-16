package com.example.wifidrop

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.wifidrop.presentation.P2pResolvedTarget

// Discovery labels and ordering can change on refresh. The route, address and peer ID matter.
internal fun needsDraftRecipientReview(
    original: List<P2pResolvedTarget>, current: List<P2pResolvedTarget>
): Boolean {
    fun keys(targets: List<P2pResolvedTarget>) = targets.map { Triple(it.mode, it.ip, it.peerId) }.toSet()
    return original.isNotEmpty() && current.isNotEmpty() && keys(original) != keys(current)
}

private val recipientsSaver = listSaver<List<P2pResolvedTarget>, String>(
    save = { recipients -> recipients.flatMap { listOf(it.mode.name, it.ip, it.peerId.orEmpty(), it.label.orEmpty()) } },
    restore = { items -> items.chunked(4).map {
        P2pResolvedTarget(it[2].ifBlank { null }, it[1], it[3].ifBlank { null }, ConnectionMode.fromStored(it[0]))
    } }
)

private fun List<P2pResolvedTarget>.describeRecipients() = joinToString("\n") {
    val name = it.label.orEmpty()
    if (name.isBlank() || name == it.ip) it.ip else "$name (${it.ip})"
}

/**
 * Track the destination of prepared direct content even while another tab is open.
 * This covers changes from the connection tab, reconnects and multi-recipient Direct.
 * Adopting the new audience never invokes the send action.
 */
@Composable
internal fun protectDirectDraft(
    actions: P2pScreenEventWiring,
    targets: List<P2pResolvedTarget>,
    channel: ChatChannel,
    hasDirectContent: Boolean
): P2pScreenEventWiring {
    var original by rememberSaveable(stateSaver = recipientsSaver) { mutableStateOf(emptyList<P2pResolvedTarget>()) }
    var proposed by remember { mutableStateOf<List<P2pResolvedTarget>?>(null) }
    LaunchedEffect(hasDirectContent, targets, channel) {
        if (!hasDirectContent) original = emptyList()
        else if (original.isEmpty() && channel == ChatChannel.DIRECT && targets.isNotEmpty()) original = targets
        if (!hasDirectContent || channel != ChatChannel.DIRECT || targets.isEmpty() ||
            proposed?.let { needsDraftRecipientReview(it, targets) } == true) proposed = null
    }
    if (channel != ChatChannel.DIRECT || !hasDirectContent || !needsDraftRecipientReview(original, targets)) return actions
    proposed?.takeUnless { needsDraftRecipientReview(it, targets) }?.let { choice ->
        AlertDialog(
            onDismissRequest = { proposed = null },
            title = { Text(stringResource(R.string.draft_retarget_title)) },
            text = {
                Text(
                    stringResource(R.string.draft_retarget_body, original.describeRecipients()) + "\n\n" +
                        stringResource(R.string.draft_retarget_to, choice.describeRecipients()) + "\n\n" +
                        stringResource(R.string.draft_retarget_no_send),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { original = choice; proposed = null }) {
                    Text(stringResource(R.string.draft_retarget_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { proposed = null }) { Text(stringResource(R.string.shell_cancel)) }
            }
        )
    }
    return actions.copy(onSendMessage = { proposed = targets })
}
