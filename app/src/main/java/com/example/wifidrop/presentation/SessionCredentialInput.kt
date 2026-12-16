package com.example.wifidrop.presentation

import android.content.ClipboardManager
import androidx.annotation.StringRes
import com.example.wifidrop.FileTransfer
import com.example.wifidrop.R
import com.example.wifidrop.appString
import com.example.wifidrop.canonicalPeerAddress

internal enum class SessionInput { CODE, PIN, PASTE }
internal class SessionEdit(val state: P2pSessionState, val feedback: P2pSessionFeedback?)

// Copy session on desktop uses one of these two label sets. Single-line editors and
// clipboard bridges can turn CRLF into spaces. Accept only a whole, bounded record.
private val desktopSession = Regex(
    """Qetara\s+(?:IP:\s+([0-9.]{7,15})\s+)?(Puerto|Port):\s+([0-9]{1,5})\s+(Código|Code):\s+([A-Za-z0-9]{4,32})\s+PIN:\s+([0-9]{6})"""
)
private const val SESSION_TEXT_LIMIT = 256

/** Called only from the explicit paste action. Never read a URI, log the clip or change the target. */
internal fun readSessionText(clipboard: ClipboardManager): String = runCatching {
    clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text
        ?.takeIf { it.length <= SESSION_TEXT_LIMIT }?.toString().orEmpty()
}.getOrDefault("")

/** A paste can prepare fields for review. It never applies them or starts a connection. */
internal fun P2pSessionState.editSessionInput(raw: String, input: SessionInput): SessionEdit {
    fun error(@StringRes message: Int, vararg args: Any) = SessionEdit(this, P2pSessionFeedback(appString(message, *args), isError = true))
    val invalid = when (input) {
        SessionInput.PIN -> R.string.session_invalid_pin_input
        SessionInput.CODE -> R.string.session_invalid_code_input
        SessionInput.PASTE -> R.string.session_invalid_clip
    }
    if (syncing) return error(R.string.pr_session_review)
    if (raw.length > SESSION_TEXT_LIMIT) return error(invalid)
    val text = raw.trim()
    if (raw.isNotEmpty() && text.isEmpty()) return error(invalid)
    if (input == SessionInput.PIN) {
        if (text.length > 6 || text.any { it !in '0'..'9' }) return error(invalid)
        return SessionEdit(editCredentials { it.copy(pin = text) }, null)
    }
    if (input == SessionInput.PASTE && text.isEmpty()) return error(R.string.pr_clipboard_empty)
    val minimum = if (input == SessionInput.PASTE) 4 else 0
    if (text.length in minimum..32 && text.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }) {
        val feedback = if (input == SessionInput.PASTE) P2pSessionFeedback(appString(R.string.pr_session_code_pasted)) else null
        return SessionEdit(editCredentials { it.copy(token = normalizeSessionToken(text)) }, feedback)
    }

    val record = desktopSession.matchEntire(text) ?: return error(invalid)
    val (address, portLabel, port, codeLabel, code, pin) = record.destructured
    if ((portLabel == "Puerto") != (codeLabel == "Código")) return error(invalid)
    if (port.toInt() != FileTransfer.DEFAULT_PORT) return error(R.string.session_clip_port, FileTransfer.DEFAULT_PORT)
    val target = connectionTargetIp?.let(::canonicalPeerAddress) ?: return error(R.string.session_select_before_paste)
    if (address.isNotEmpty()) {
        val copied = canonicalPeerAddress(address) ?: return error(invalid)
        if (copied != target) return error(R.string.session_clip_other_address, copied)
    }
    val proposed = SessionCredentialDraft(normalizeSessionToken(code), pin)
    return SessionEdit(editCredentials { proposed }, P2pSessionFeedback(appString(R.string.session_pasted_for_review)))
}
