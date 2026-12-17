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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import java.awt.event.KeyEvent as AwtKeyEvent
import java.io.File
import java.util.Locale
import javax.swing.SwingUtilities
import org.jetbrains.skia.Bitmap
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
        if (args.getOrNull(1) == "small") return verifySmallWindow(output)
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
        val copiedSessions = mutableListOf<String?>()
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
            onCopySession = { copiedSessions.add(it) },
            onDeviceNameChange = { state = state.copy(deviceName = it) },
            onRemoveFile = { removed -> state = state.copy(filePaths = state.filePaths.filterNot { it == removed.absolutePath }) },
            onSend = { fileSends++; state = state.copy(sendingPhase = DesktopTaskPhase.RUNNING, sendingStatus = desktopCopy("Enviando…", "Sending…")) },
            onCancelSend = { state = state.copy(sendingPhase = DesktopTaskPhase.IDLE, sendingStatus = desktopCopy("Envío cancelado.", "Sending cancelled."),
                sendingOutcome = DesktopSendOutcome.CANCELLED) }
        )
        var windowFocused by mutableStateOf(true)
        val scene = onEdt {
            ImageComposeScene(1160, 800, density = Density(1f)) {
                val original = LocalWindowInfo.current
                val window = remember(original) {
                    object : WindowInfo by original {
                        override val isWindowFocused: Boolean get() = windowFocused
                    }
                }
                CompositionLocalProvider(LocalWindowInfo provides window) {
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
        }
        var frame = 0L
        fun render() = onEdt { repeat(5) { scene.render(++frame * 16_666_667L).close() } }
        // Inspect only the synthetic field value, excluding the border, label and reveal button.
        fun fieldPixels(y: Int) = onEdt {
            scene.render(++frame * 16_666_667L).use { image ->
                Bitmap().use { pixels ->
                    check(pixels.allocN32Pixels(96, 22))
                    check(image.readPixels(pixels, 797, y))
                    IntArray(96 * 22) { pixels.getColor(it % 96, it / 96) }
                }
            }
        }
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
                val masked = fieldPixels(292)
                check(masked.any { (it and 0xff) < 140 } && fieldPixels(212).any { (it and 0xff) < 140 }) {
                    "Active session credentials should be legible while locked"
                }
                click(1071, 303)
                val visible = fieldPixels(292)
                check(!visible.contentEquals(masked)) { "Could not reveal active PIN" }
                onEdt { windowFocused = false }
                render()
                check(masked.contentEquals(fieldPixels(292))) { "PIN stayed visible in background" }
                click(1071, 303)
                check(masked.contentEquals(fieldPixels(292))) { "Inactive window revealed PIN" }
                onEdt { windowFocused = true }
                render()
                check(masked.contentEquals(fieldPixels(292))) { "Focus restored the PIN" }
                click(1071, 303)
                check(visible.contentEquals(fieldPixels(292)))
                onEdt { state = state.copy(token = "QETARA24", pin = "654321") }
                render()
                check(masked.contentEquals(fieldPixels(292))) { "New session inherited PIN visibility" }
                onEdt { state = state.copy(token = initial.token, pin = initial.pin) }
                render()
                println("PASS legible locked credentials, PIN focus loss, return and session replacement")
            }
            val wifi = LocalNetworkEndpoint("Wi-Fi", "192.168.1.20", 0)
            val vpn = LocalNetworkEndpoint("VPN", "10.8.0.4", 2)
            onEdt { state = state.copy(localEndpoints = listOf(vpn, wifi)) }
            render()
            click(948, 404)
            snapshot("choose-session-ip")
            check(copiedSessions.isEmpty())
            key(Key.Escape)
            check(copiedSessions.isEmpty())
            if (!capture) {
                click(948, 404)
                click(580, 387)
                check(copiedSessions == listOf(wifi.address))
                click(948, 404)
                click(580, 445)
                check(copiedSessions == listOf(wifi.address, vpn.address))
                click(948, 404)
                click(780, 522)
                check(copiedSessions == listOf(wifi.address, vpn.address, null))
                copiedSessions.clear()
            }
            click(948, 404)
            onEdt { state = state.copy(localEndpoints = listOf(wifi)) }
            render()
            check(copiedSessions.isEmpty())
            click(948, 404)
            check(copiedSessions == listOf(wifi.address)) { "A network change left a stale address choice visible" }
            if (!capture) println("PASS session address, explicit VPN, omit IP and network change")
            onEdt { state = state.copy(localEndpoints = initial.localEndpoints) }
            render()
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
                val beforeSettings = state
                val fullName = "A".repeat(61) + "FIN"
                onEdt { state = state.copy(receiverPhase = DesktopTaskPhase.IDLE, deviceName = fullName) }
                render()
                check(!state.settingsLocked)
                click(75, 344)
                click(242, 192)
                fun typeNameChar(c: Char) {
                    onEdt {
                        val event = AwtKeyEvent(java.awt.Canvas(), AwtKeyEvent.KEY_TYPED, 0L, 0, AwtKeyEvent.VK_UNDEFINED, c)
                        scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, c.code, nativeEvent = event))
                    }
                    render()
                }
                typeNameChar('X')
                check(state.deviceName == fullName) { "Overlong edit deleted the end of the display name" }
                snapshot("full-name")
                key(Key.A, ctrl = true)
                typeNameChar('Q')
                check(state.deviceName == "Q") { "Could not replace the name after reaching the limit" }
                snapshot("replaced-name")
                onEdt { state = beforeSettings }
                render()
            }
            click(74, 230)
            check(chatVisible && !flash) { "Chat did not regain visibility" }
            snapshot("back-to-chat")
            println("PASS workspace navigation and display name edits at the limit")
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

    /** The shortest client area on a small display, including the full sidebar at 200% text. */
    private fun verifySmallWindow(output: File) {
        val state = DesktopDesignPreview.workspaceFixture(emptyList(), "empty")
        val batch = DesktopDesignPreview.approvalFixture("flash-approval-many")
        var flash by mutableStateOf(false)
        var approval by mutableStateOf<com.example.wifidrop.protocol.flash.FlashApproval?>(null)
        var confirmExit by mutableStateOf(false)
        val decisions = mutableListOf<Boolean>()
        var closed = false
        val actions = DesktopDesignPreview.previewActions().copy(
            onOpenFlash = { flash = true }, onLeaveFlash = { flash = false }
        )
        val scene = onEdt {
            ImageComposeScene(640, 440, density = Density(1f, 2f)) {
                MaterialTheme(colors = qetaraDesktopColors, typography = qetaraTypography, shapes = qetaraShapes) {
                    DesktopWorkspace(state, actions, flashVisible = flash,
                        chatContent = {}, activityContent = {}, flashContent = {})
                    approval?.let { request ->
                        DesktopFlashApprovalDialog(request, 1, 1_000L) { decisions += it; approval = null }
                    }
                    if (confirmExit) DesktopCloseConfirmationDialog(
                        onContinue = { confirmExit = false }, onExit = { closed = true }, busy = true, hasUnsentText = true)
                }
            }
        }
        var frame = 0L
        fun render(steps: Int = 5) = onEdt { repeat(steps) { scene.render(++frame * 16_666_667L).close() } }
        fun snapshot(name: String) = onEdt {
            scene.render(++frame * 16_666_667L).use { image ->
                checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use {
                    File(output, "small-$name.png").writeBytes(it.bytes)
                }
                Bitmap().use { pixels ->
                    check(pixels.allocN32Pixels(640, 440))
                    check(image.readPixels(pixels, 0, 0))
                    // Avoid the scrollbar, the pointer and any button hover effects.
                    fun region(top: Int, height: Int) = IntArray(520 * height) { pixels.getColor(50 + it % 520, top + it / 520) }
                    listOf(region(20, 34), region(75, 140), region(248, 58))
                }
            }
        }
        fun click(x: Int, y: Int) {
            onEdt {
                for (type in listOf(PointerEventType.Move, PointerEventType.Press, PointerEventType.Release)) {
                    scene.sendPointerEvent(type, Offset(x.toFloat(), y.toFloat()))
                }
            }
            render()
        }
        try {
            render()
            snapshot("menu")
            click(65, 374)
            check(flash) { "Flash was hidden below the fold" }
            click(65, 78)
            check(!flash) { "Could not return to Share" }
            println("PASS all the way to Flash and back without scrolling the sidebar")
            onEdt { approval = batch }
            render()
            val before = snapshot("approval")
            click(474, 394)
            check(decisions.isEmpty() && approval == batch)
            onEdt {
                val position = Offset(260f, 160f)
                scene.sendPointerEvent(PointerEventType.Move, position)
                scene.sendPointerEvent(PointerEventType.Scroll, position, scrollDelta = Offset(0f, 2_000f))
            }
            render(32)
            val after = snapshot("scrolled")
            check(!before[1].contentEquals(after[1])) { "The batch did not scroll" }
            check(before[0].contentEquals(after[0]) && before[2].contentEquals(after[2])) { "The title or the verification code moved" }
            check(after[2].any { (it and 0xFFFFFF) == 0x0A6B77 }) { "Verification code not visible" }
            println("PASS scrolling a batch keeps the title and verification code in place")
            click(60, 338)
            onEdt { approval = batch.copy(requestId = "next", verificationCode = "6789 ABCD EF01 3456") }
            render()
            click(474, 394)
            check(decisions.isEmpty()) { "Approval reused a comparison from a previous request" }
            click(60, 338)
            click(474, 394)
            check(decisions == listOf(true)) { "Approval was not reachable" }
            onEdt { approval = batch }
            render()
            click(if (Locale.getDefault().language == "en") 338 else 250, 394)
            check(decisions == listOf(true, false)) { "Rejection was not reachable" }
            println("PASS compare, replace, approve and reject at 200%")
            onEdt { confirmExit = true }
            render()
            snapshot("exit")
            onEdt {
                scene.sendKeyEvent(KeyEvent(Key.Escape, KeyEventType.KeyDown))
                scene.sendKeyEvent(KeyEvent(Key.Escape, KeyEventType.KeyUp))
            }
            render()
            check(!confirmExit && !closed) { "Escape must continue without discarding work" }
            println("PASS Escape returns from the exit prompt")
        } catch (failure: Throwable) {
            snapshot("failure")
            throw failure
        } finally {
            onEdt { scene.close() }
        }
    }

    private fun <T> onEdt(action: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return action()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }
}
