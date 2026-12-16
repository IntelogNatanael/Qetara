package com.example.wifidrop.pc

import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import java.io.File
import java.util.Locale
import javax.swing.SwingUtilities
import org.jetbrains.skia.EncodedImageFormat

/** Exercises production controls off screen. All callbacks use local synthetic state. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
object DesktopWorkspaceInteractionPreview {
    @JvmStatic
    fun main(args: Array<String>) {
        val language = args.getOrElse(2) { "es" }
        require(language in listOf("es", "en"))
        Locale.setDefault(Locale.forLanguageTag(language))
        val output = File(args.firstOrNull() ?: ".local/desktop-ux").absoluteFile
        check(output.isDirectory || output.mkdirs())
        val capture = args.getOrNull(1) == "capture"
        val file = File(output, "Notas de ejemplo.txt").apply { writeText("Prueba local.\n") }
        val other = File(output, "Datos.csv").apply { writeText("mes,valor\n1,10\n") }
        val initial = DesktopDesignPreview.workspaceFixture(listOf(file, other), "selected")
        var state by mutableStateOf(initial.copy(receiverPhase = DesktopTaskPhase.RUNNING, receiverStatus = desktopCopy("Recepción activa.", "Receiving on.")))
        val recipient = state.peers.first()
        var scope by mutableStateOf(DesktopChatScope.DIRECT)
        var joined by mutableStateOf(false)
        var automatic by mutableStateOf(false)
        var draft by mutableStateOf("Listo 🙂")
        var attached by mutableStateOf("")
        var active by mutableStateOf(false)
        var sent = 0
        var cancelled = 0
        var refreshes = 0
        var fileSends = 0
        var chatVisible = false
        var flash by mutableStateOf(false)
        var approval by mutableStateOf<com.example.wifidrop.protocol.flash.FlashApproval?>(null)
        val decisions = mutableListOf<Boolean>()
        val memory = DesktopFlashController(output) { _, _, _ -> error("No transport allowed during offline checks") }
        val messages = listOf(DesktopChatEntry("11:00", scope, DesktopChatDirection.INCOMING, recipient.label, recipient.ip,
            "¿Ya tienes el informe?", peerId = recipient.id))
        val actions = DesktopDesignPreview.previewActions().copy(
            onOpenFlash = { flash = true }, onLeaveFlash = { flash = false },
            onChatVisibilityChange = { chatVisible = it },
            onRemoveFile = { removed -> state = state.copy(filePaths = state.filePaths.filterNot { it == removed.absolutePath }) },
            onSend = { fileSends++; state = state.copy(sendingPhase = DesktopTaskPhase.RUNNING, sendingStatus = desktopCopy("Enviando…", "Sending…")) },
            onCancelSend = { state = state.copy(sendingPhase = DesktopTaskPhase.IDLE, sendingStatus = desktopCopy("Envío cancelado.", "Sending cancelled."),
                sendingOutcome = DesktopSendOutcome.CANCELLED) }
        )
        val scene = onEdt {
            ImageComposeScene(1160, 800, density = Density(1f)) {
                MaterialTheme(colors = qetaraDesktopColors, typography = qetaraTypography, shapes = qetaraShapes) {
                    DesktopWorkspace(state, actions, initialTab = WorkspaceTab.CHAT, flashVisible = flash,
                        chatContent = { openReceive ->
                            DesktopChatTabs(scope, emptyMap(), joined,
                                onDirect = { scope = DesktopChatScope.DIRECT },
                                onChannel = { scope = DesktopChatScope.GLOBAL_LAN; joined = true },
                                onLeave = { joined = false; scope = DesktopChatScope.DIRECT })
                            DesktopChatScopeContent(scope, listOf(recipient.copy(globalLanJoined = joined)), recipient,
                                onSelectDirectPeer = {}, globalLanJoined = joined, draft = draft, onDraftChange = { draft = it },
                                attachmentPath = attached, onChooseAttachment = { attached = file.absolutePath },
                                onClearAttachment = { attached = "" }, messages = messages,
                                status = desktopCopy("Mensaje de prueba", "Test message"), messagePhase = if (active) DesktopTaskPhase.RUNNING else DesktopTaskPhase.IDLE,
                                discoveryStatus = desktopCopy("1 equipo disponible.", "1 device available."), discoveryPhase = DesktopTaskPhase.IDLE,
                                onRefreshLan = { refreshes++ }, onSend = { sent++; active = true },
                                autoDownloadChannelFiles = automatic, onAutoDownloadChannelFilesChange = { automatic = it },
                                onDownloadChannelFileOffer = {}, onCancelSend = { cancelled++; active = false },
                                receiverActive = true, onOpenReceive = openReceive)
                        }, activityContent = {},
                        flashContent = { DesktopFlashPanel(memory, "Laptop", emptyList(), actions.onLeaveFlash, {}, {}) })
                    approval?.let { request ->
                        DesktopFlashApprovalDialog(request, 1, 1_000L) { decisions += it; approval = null }
                    }
                }
            }
        }
        var frame = 0L
        fun render() = onEdt { repeat(5) { scene.render(++frame * 16_666_667L).close() } }
        fun snapshot(name: String) {
            render()
            val bytes = onEdt {
                scene.render(++frame * 16_666_667L).use { image ->
                    checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                }
            }
            File(output, "workspace-$name.png").writeBytes(bytes)
        }
        fun click(x: Int, y: Int) {
            onEdt {
                for (type in listOf(PointerEventType.Move, PointerEventType.Press, PointerEventType.Release)) {
                    scene.sendPointerEvent(type, Offset(x.toFloat(), y.toFloat()))
                }
            }
            render()
        }
        fun key(key: Key, ctrl: Boolean = false, repeat: Int = 1) {
            onEdt {
                repeat(repeat) { scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyDown, isCtrlPressed = ctrl)) }
                scene.sendKeyEvent(KeyEvent(key, KeyEventType.KeyUp, isCtrlPressed = ctrl))
            }
            render()
        }
        try {
            snapshot("direct")
            if (!capture) {
                check(chatVisible)
                click(378, 650)
                key(Key.Enter)
                check(draft.contains('\n') && sent == 0) { "Enter should insert a line" }
                key(Key.F, ctrl = true)
                snapshot("search")
                val before = draft
                key(Key.Enter)
                check(draft == before && sent == 0) { "Search stole or changed the draft" }
                key(Key.Escape)
                click(378, 650)
                key(Key.Enter, ctrl = true, repeat = 5)
                check(sent == 1 && active) { "Held Ctrl + Enter must only submit once" }
                key(Key.Enter, ctrl = true)
                check(sent == 1) { "Busy submit was accepted" }
                snapshot("sending")
                click(1054, 656)
                check(cancelled == 1 && !active) { "Cancel was inaccessible" }
                onEdt { draft = "a".repeat(1_999) + "🙂" }
                render()
                click(400, 642)
                key(Key.Enter, ctrl = true)
                check(sent == 1 && draft.length == 2001 && draft.endsWith("🙂")) { "Overflow was lost or submitted" }
                onEdt { draft = before }
                render()
                println("PASS direct editor, search, cancellation and long draft")
            }
            click(372, 126)
            snapshot("channel")
            if (!capture) {
                check(joined && scope == DesktopChatScope.GLOBAL_LAN)
                click(995, 178)
                snapshot("downloads")
                click(426, 348)
                check(automatic)
                key(Key.Escape)
                click(1060, 125)
                check(!joined && scope == DesktopChatScope.DIRECT)
                println("PASS channel membership and downloads")
            } else {
                click(995, 178)
                snapshot("downloads")
                key(Key.Escape)
                click(1060, 125)
            }
            click(304, 177)
            snapshot("receivers")
            if (!capture) {
                click(795, 510)
                check(refreshes == 1) { "Refresh button did not trigger a search" }
            }
            key(Key.Escape)
            click(73, 422)
            snapshot("flash")
            check(flash && !chatVisible) { "Opening Flash did not hide chat" }
            click(64, 119)
            snapshot("share")
            check(!flash && !chatVisible) { "Navigation left the wrong workspace active" }
            if (!capture) {
                click(684, 286)
                check(state.filePaths == listOf(other.absolutePath)) { "Did not remove the intended attachment" }
                check(file.isFile && other.isFile)
                click(1032, 741)
                check(fileSends == 1 && state.sendingBusy) { "Share action unavailable" }
                snapshot("file-sending")
                click(1032, 741)
                check(!state.sendingBusy && state.sendingOutcome == DesktopSendOutcome.CANCELLED)
                check(state.filePaths == listOf(other.absolutePath))
                println("PASS remove, send, cancel and keep original files")
            }
            click(74, 230)
            check(chatVisible && !flash) { "Chat did not regain visibility" }
            snapshot("back-to-chat")
            println("PASS workspace navigation")
            val first = DesktopDesignPreview.approvalFixture("flash-approval-receive")
            onEdt { approval = first }
            snapshot("approval")
            if (!capture) {
                click(764, 625)
                check(decisions.isEmpty() && approval == first) { "Disabled approval responded to input: $decisions" }
                click(60, 200)
                check(decisions.isEmpty() && approval == first) { "Clicking outside dismissed verification" }
                click(375, 570)
                snapshot("compared")
                onEdt { approval = first.copy(requestId = "second", verificationCode = "6789 ABCD EF01 3456") }
                render()
                click(764, 625)
                check(decisions.isEmpty()) { "Old comparison enabled another request" }
                click(375, 570)
                click(764, 625)
                check(decisions == listOf(true)) { "Expected one explicit approval" }
                onEdt { approval = first }
                render()
                key(Key.Escape)
                check(decisions == listOf(true, false))
                println("PASS explicit verification, replacement and rejection")
            }
        } catch (failure: Throwable) {
            snapshot("failure")
            throw failure
        } finally {
            onEdt { scene.close(); memory.close() }
        }
    }

    private fun <T> onEdt(action: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return action()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }
}
