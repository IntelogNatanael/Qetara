package com.example.wifidrop

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.wifidrop.presentation.*
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Production connection controls. All peer data and credentials are synthetic and kept in memory. */
internal class MobileConnectionUiScenario(
    private val instrumentation: Instrumentation,
    private val expectedLanguage: String?
) {
    private val ui = MobileUiScenarioSupport(instrumentation)
    private val session = mutableStateOf(P2pSessionState(
        "QETARAQA", "123456", System.currentTimeMillis() + 600_000,
        localDeviceIdShort = "qa", connectionNetworkKey = "fixture"
    ))
    private val target = P2pResolvedTarget("pc", "192.168.1.20", "Laptop QA", ConnectionMode.LAN)
    private val mode = mutableStateOf(ConnectionMode.WIFI_DIRECT)
    private val expired = mutableStateOf(false)
    private val busy = mutableStateOf(false)
    private val unanswered = mutableStateOf(false)
    private val advanced = mutableStateOf(false)
    private var permissionRequests = 0
    private var connectionAttempts = 0
    private var chatOpens = 0
    private var appliedAddress = ""
    private val clipboard = instrumentation.targetContext.getSystemService(ClipboardManager::class.java)
    private var editFeedback: P2pSessionFeedback? = null

    private fun input(text: String, source: SessionInput) {
        val edit = session.value.editSessionInput(text, source)
        editFeedback = edit.feedback
        session.value = edit.state
    }

    fun run() {
        val context = instrumentation.targetContext
        val result = Bundle()
        val checks = mutableListOf<String>()
        var previous: ClipData? = null
        var restoreClipboard = false
        var activity: FlashActivity? = null
        var directory: File? = null
        try {
            val language = context.resources.configuration.locales[0].language
            expectedLanguage?.let { check(it == language) }
            result.putString("effective_language", language)
            check(FlashAndroidRuntime.state.value.phase == FlashAndroidPhase.OFF)
            val output = File(context.getExternalFilesDir(null) ?: context.cacheDir,
                "qa/connection-ui-${System.currentTimeMillis()}").apply { check(mkdirs()) }
            directory = output
            result.putString("output_directory", output.absolutePath)
            val host = instrumentation.startActivitySync(Intent(context, FlashActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as FlashActivity
            activity = host
            val initial = MobileMessagesUiScenario.chatFixture(false).copy(
                permissionGranted = false, lanLocalIp = "192.168.1.10",
                localLanAddresses = setOf("192.168.1.10", "192.168.1.11"), vpnActive = true)
            instrumentation.runOnMainSync {
                host.setContent {
                    QetaraTheme {
                        Surface(Modifier.fillMaxSize()) {
                            Box(Modifier.safeDrawingPadding().imePadding().padding(12.dp)) { Fixture(initial) }
                        }
                    }
                }
            }
            fun click(label: Int) {
                val text = appString(label)
                ui.scrollTo(text)
                ui.click(text)
            }
            ui.visible(appString(R.string.conn_allow_discovery))
            click(R.string.session_connect_pc)
            ui.await("LAN without nearby-device permission") { mode.value == ConnectionMode.LAN }
            check(permissionRequests == 0)
            checks += "permission_free_pc_shortcut"
            click(R.string.conn_connect_ip_address)
            ui.visible(appString(R.string.conn_other_device_ip))
            ui.edit("192.168.1.011")
            ui.visible(appString(R.string.session_own_address))
            assertDisabled(R.string.conn_connect_ip)
            check(connectionAttempts == 0)
            ui.capture(host, output, "manual-secondary-local-address")
            checks += "second_local_address_is_rejected"
            ui.edit("192.168.1.020")
            click(R.string.conn_connect_ip)
            ui.visible(appString(R.string.session_edit_requirements))
            check(connectionAttempts == 1 && session.value.connectionTargetIp == target.ip)
            check(session.value.editorValues == SessionCredentialDraft("", ""))
            check(ui.matching("QETARAQA") == null)
            checks += "pc_manual_pairing_opens_without_local_codes"

            // A desktop in the other language copied its credentials with a leading zero in the PIN.
            val details = if (language == "es") "Port: 8988\r\nCode: DEMO8942" else "Puerto: 8988\r\nCódigo: DEMO8942"
            val copied = "Qetara\r\nIP: ${target.ip}\r\n$details\r\nPIN: 012345"
            instrumentation.runOnMainSync {
                previous = clipboard.primaryClip
                restoreClipboard = true
                copySensitiveText(context, "QA", copied)
            }
            click(R.string.conn_paste_code)
            ui.await("desktop session in draft") { session.value.editorValues == SessionCredentialDraft("DEMO8942", "012345") }
            check(editFeedback?.isError == false && session.value.confirmation == null && session.value.token == "QETARAQA")
            check(session.value.pin == "123456" && connectionAttempts == 1 && chatOpens == 0)
            ui.scrollTo(appString(R.string.session_check_pair))
            ui.visible(appString(R.string.session_check_pair))
            ui.scrollTo(appString(R.string.msg_pin_six_digits))
            ui.await("PIN concealed") { ui.nodes().any { it.isPassword && it.isEditable && it.isVisibleToUser } }
            check(ui.matching("012345") == null)
            ui.scrollTo(appString(R.string.conn_use_session))
            ui.visible("${target.label} · ${target.ip}")
            checks += "selected_device_and_address_visible_when_confirming_pasted_session"
            // Let the system clipboard overlay leave the frame before saving the review screen.
            if (android.os.Build.VERSION.SDK_INT >= 33) SystemClock.sleep(5_000)
            ui.capture(host, output, "desktop-paste-review")
            checks += "opposite_language_session_paste_stages_both_fields_with_hidden_pin"
            instrumentation.runOnMainSync { copySensitiveText(context, "QA", copied.replace(target.ip, "192.168.1.21")) }
            click(R.string.conn_paste_code)
            ui.await("reject mismatch") { editFeedback?.isError == true }
            check(session.value.editorValues == SessionCredentialDraft("DEMO8942", "012345"))
            check(session.value.connectionTargetIp == target.ip && session.value.confirmation == null && connectionAttempts == 1)
            click(R.string.session_discard_changes)
            ui.await("discard") { session.value.credentialDraft == null }
            check(session.value.editorValues == SessionCredentialDraft("", ""))
            checks += "mismatched_session_preserves_draft_and_target_then_discard_restores_fields"
            editCredential("TEST7890", password = false)
            editCredential("456", password = true)
            ui.await("partial pair") { session.value.editorValues == SessionCredentialDraft("TEST7890", "456") }
            assertDisabled(R.string.conn_use_session)
            check(session.value.token == "QETARAQA" && session.value.pin == "123456" && session.value.confirmation == null)
            check(!session.value.editorValues.complete && connectionAttempts == 1 && chatOpens == 0)
            instrumentation.runOnMainSync { expired.value = true }
            click(R.string.conn_renew_session)
            ui.await("renew without silently applying") { !expired.value && session.value.credentialDraft != null }
            check(session.value.editorValues == SessionCredentialDraft("TEST7890", "456"))
            checks += "renewal_preserves_partial_fields_and_requires_explicit_apply"
            editCredential("456789", password = true)
            instrumentation.runOnMainSync { busy.value = true }
            ui.scrollTo(appString(R.string.session_wait_transfer))
            assertDisabled(R.string.conn_use_session)
            instrumentation.runOnMainSync { busy.value = false }
            check(session.value.editorValues.complete)
            // Refresh the entire accessibility ancestry after switching from read-only to enabled.
            ui.enabledClickTarget(ui.visible(appString(R.string.conn_use_session)))
            ui.capture(host, output, "manual-credentials-concealed")
            click(R.string.conn_use_session)
            ui.await("pair applied once, no automatic navigation") { session.value.confirmation?.peerIp == target.ip }
            check(session.value.credentialDraft == null && chatOpens == 0 && connectionAttempts == 1)
            click(R.string.conn_open_chat)
            check(chatOpens == 1)
            checks += "busy_blocks_replacement_explicit_apply_and_chat"
            val confirmed = session.value.confirmation
            instrumentation.runOnMainSync { unanswered.value = true }
            ui.scrollTo(appString(R.string.conn_previous_device))
            ui.visible(appString(R.string.conn_scan_no_reply))
            ui.visible(appString(R.string.lan_vpn_help))
            check(ui.matching(appString(R.string.conn_session_confirmed_hint)) == null)
            ui.capture(host, output, "vpn-local-no-reply")
            click(R.string.conn_search_again)
            ui.await("the selection is available again") { !unanswered.value }
            ui.visible(appString(R.string.conn_open_chat))
            check(session.value.confirmation == confirmed && session.value.connectionTargetIp == target.ip)
            checks += "last_search_failed_retry_keeps_selected_session"
            instrumentation.runOnMainSync { advanced.value = true }
            ui.visible(appString(R.string.shell_destination_ip))
            ui.edit("192.168.1.1")
            ui.visible(appString(R.string.session_use_address))
            check(appliedAddress.isEmpty())
            ui.edit("192.168.1.11")
            ui.visible(appString(R.string.session_own_address))
            assertDisabled(R.string.session_use_address)
            click(R.string.shell_cancel)
            check(appliedAddress.isEmpty())
            ui.edit("192.168.1.21")
            click(R.string.session_use_address)
            check(appliedAddress == "192.168.1.21")
            checks += "advanced_address_requires_explicit_apply_after_edit"
            result.putString("result", "PASS")
        } catch (error: Throwable) {
            result.putString("result", "FAIL")
            result.putString("failure", error.stackTraceToString())
            if (activity != null && directory != null) runCatching { ui.capture(activity, directory, "failure-app-only") }
        } finally {
            activity?.let { host -> instrumentation.runOnMainSync {
                if (restoreClipboard) {
                    if (previous != null) clipboard.setPrimaryClip(previous!!)
                    else if (android.os.Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip()
                    else clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
                host.finish()
            } }
            result.putString("checks", checks.joinToString(","))
            result.putInt("checks_passed", checks.size)
            directory?.let { File(it, "manifest.json").writeText(JSONObject().put("captures", ui.captures)
                .put("checks", JSONArray(checks)).put("network", false).put("synthetic", true).toString(2)) }
            instrumentation.finish(if (result.getString("result") == "PASS") Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
        }
    }

    private fun assertDisabled(label: Int) {
        val text = appString(label)
        ui.scrollTo(text)
        ui.await("disabled action $text") {
            var node = ui.matching(text)
            // The label and its parent are cached separately across an enabled -> disabled transition.
            while (node != null && node.refresh()) {
                if (node.isClickable || node.className?.toString() == "android.widget.Button") {
                    return@await !node.isEnabled
                }
                node = node.parent
            }
            false
        }
    }

    private fun editCredential(value: String, password: Boolean) {
        ui.scrollTo(appString(if (password) R.string.msg_pin_six_digits else R.string.conn_session_code))
        ui.await("credential editor") {
            ui.nodes().any { it.isEditable && it.isPassword == password && it.isVisibleToUser }
        }
        val field = ui.nodes().first { it.isEditable && it.isPassword == password && it.isVisibleToUser }
        check(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }))
        instrumentation.waitForIdleSync()
    }

    @Composable
    private fun Fixture(initial: P2pScreenState) {
        val current = session.value
        val state = initial.copy(
            activeConnectionMode = mode.value,
            connectionViewMode = if (mode.value == ConnectionMode.LAN) ConnectionViewMode.LAN else ConnectionViewMode.WIFI_DIRECT,
            resolvedTargetIp = current.connectionTargetIp, resolvedTargetLabel = target.label,
            lanUnansweredIps = if (unanswered.value) setOf(target.ip) else emptySet(),
            targetIp = current.connectionTargetIp.orEmpty(), sessionReady = current.confirmation != null,
            sessionPin = current.pin, authToken = current.token, credentialDraft = current.credentialDraft,
            tokenSyncStatus = current.syncStatus, sessionExpired = expired.value, transferBusy = busy.value
        )
        if (advanced.value) {
            var edit by remember { mutableStateOf<String?>(null) }
            Column { AdvancedDestinationEditor(state, edit, { edit = it }, { appliedAddress = it }) }
            return
        }
        P2pConnectTab(
            state, onModeChange = { mode.value = it }, onRequestPermission = { permissionRequests++ },
            onOpenWifiSettings = {}, onStartHost = {}, onStartClient = {}, onCancelConnect = {},
            onDisconnect = {}, onConnectToPeer = {}, onScan = { unanswered.value = false }, onCancelScan = {},
            onUsePeer = { ip ->
                connectionAttempts++
                session.value = session.value.copy(connectionTargetIp = ip, connectionTargetPeerId = target.peerId,
                    syncStatus = appString(R.string.pr_error_manual_pairing))
            },
            onSyncSession = {}, onConfirmManualSession = {
                val next = session.value.applyCredentialDraft(target, "fixture", busy.value,
                    System.currentTimeMillis(), SystemClock.elapsedRealtime(), appString(R.string.pr_session_prepared))
                if (next != null) session.value = next
                next != null
            },
            onDiscardSessionChanges = { session.value = session.value.copy(credentialDraft = null) },
            onRenewSession = {
                session.value = session.value.renewLocalSession(30, System.currentTimeMillis())
                expired.value = false
            },
            onTokenChange = { raw -> input(raw, SessionInput.CODE) },
            onPinChange = { raw -> input(raw, SessionInput.PIN) },
            onCopyToken = {}, onPasteToken = { input(readSessionText(clipboard), SessionInput.PASTE) },
            onOpenSend = {}, onOpenChat = { chatOpens++ },
            onSaveFavorite = {}, onSkipFavorite = {}, onTrustPeer = {}, onRequestForgetPeer = {}
        )
    }
}
