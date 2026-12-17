package com.example.wifidrop.pc

import androidx.compose.material.MaterialTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.wifidrop.protocol.flash.*
import java.awt.event.KeyEvent as AwtKeyEvent
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import org.jetbrains.skia.EncodedImageFormat

/**
 * Manual interaction smoke tool for the production desktop composables; deliberately not JUnit.
 * Arguments: output directory, optional points.json, optional capture|run (default capture).
 * Coordinates must be measured from the current rendered workspace at the configured dimensions.
 * Example JSON shape (replace points with observed positions):
 * {"width":1160,"height":800,"editor":[0,0],"paste":[0,0],"receiver":[0,0],
 *  "receiverChoice":[0,0],"viewText":[0,0],"copyText":[0,0]}
 * The last two points are optional and refer to the received-text card and its open dialog.
 * No OS input, system clipboard, live transport, preferences, reflection or test UI dependencies.
 */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
object DesktopFlashInteractionPreview {
    private const val INITIAL_DRAFT = "Revisión del proyecto: áéíóú 🙂\nConserva este borrador."
    private const val PASTED_TEXT = "Texto pegado — ñ, á y 🙂\nSegunda línea completa."
    private val RECEIVED_TEXT = "Texto recibido completo: áéíóú 🙂\n" +
        (1..12).joinToString("\n") { "Párrafo $it: conservar este contenido al expandirlo y copiarlo." }

    @JvmStatic
    fun main(args: Array<String>) {
        val output = File(args.getOrElse(0) { ".local/design-review/interaction" }).absoluteFile
        check(output.isDirectory || output.mkdirs())
        val points = Points(args.getOrNull(1)?.let { File(it).readText() }.orEmpty())
        val mode = args.getOrElse(2) { "capture" }
        require(mode in listOf("capture", "run")) { "Mode must be capture or run" }
        if (mode == "capture") {
            Fixture(output, points, selectPeer = false).use { fixture ->
                fixture.snapshot("interaction-baseline")
                if (points.has("receiver")) {
                    fixture.click("receiver")
                    fixture.snapshot("receiver-dialog")
                    fixture.press(Key.Escape)
                }
                fixture.receiveText()
                fixture.snapshot("received-text-baseline")
                if (points.has("openChat")) {
                    fixture.click("openChat")
                    fixture.snapshot("compact-conversation")
                }
                if (points.has("viewText")) {
                    fixture.click("viewText")
                    fixture.snapshot("received-text-dialog")
                }
            }
            if (points.has("receiver")) Fixture(output, points, selectPeer = true).use { fixture ->
                fixture.transport.addAlternative()
                fixture.click("receiver")
                fixture.snapshot("multiple-receivers")
                if (points.has("alternative")) {
                    fixture.click("alternative")
                    fixture.snapshot("change-receiver")
                }
            }
            println("Captured production UI. Supply observed points and use mode run for interaction checks.")
            return
        }
        listOf("editor", "paste", "receiver", "receiverChoice").forEach { points.required(it) }
        val results = mutableListOf<String>()
        fun runCase(
            name: String, selectPeer: Boolean = true, hasReceiver: Boolean = true,
            initialDraft: String = INITIAL_DRAFT, action: Fixture.() -> Unit
        ) {
            Fixture(output, points, selectPeer, hasReceiver, initialDraft).use { fixture ->
                try {
                    fixture.action()
                    fixture.snapshot("$name-passed")
                    results += "PASS $name"
                    println(results.last())
                } catch (failure: Throwable) {
                    fixture.snapshot("$name-failed")
                    results += "FAIL $name: ${failure.message}"
                    File(output, "interaction-results.txt").writeText(results.joinToString("\n") + "\n")
                    throw failure
                }
            }
        }
        runCase("paste-empty-editor", selectPeer = false, initialDraft = "") {
            // Paste can be the first action after activation. No editor click or selection yet.
            check(clipboard.reads == 0)
            click("paste")
            assertDraft(PASTED_TEXT, "Paste did not fill the empty message")
            typeText("!")
            assertDraft(PASTED_TEXT + "!", "Could not type at the end after pasting into the empty editor")
            click("paste")
            press(Key.Enter)
            assertDraft(PASTED_TEXT + "!" + PASTED_TEXT + "\n", "Second paste lost the caret or focus")
            check(clipboard.reads == 2 && state().selectedPeer == null && transport.sentTexts.isEmpty())
        }
        runCase("editor-shortcut-and-paste") {
            check(clipboard.reads == 0) { "Rendering accessed the clipboard" }
            click("editor")
            moveCaretToEnd()
            press(Key.Enter)
            assertDraft(INITIAL_DRAFT + "\n", "Enter did not insert a newline in the focused editor")
            check(transport.sentTexts.isEmpty()) { "Plain Enter sent text" }
            press(Key.A, ctrl = true)
            assertDraft(INITIAL_DRAFT + "\n", "Selecting the draft changed its content")
            snapshot("editor-selected-before-paste")
            click("paste")
            check(clipboard.reads == 1) { "Pegar must read the clipboard exactly once" }
            assertDraft(PASTED_TEXT, "Pegar did not replace the selected draft exactly")
            // Pegar restores the editor's focus and caret; do not click the editor again here.
            press(Key.Enter)
            assertDraft(PASTED_TEXT + "\n", "Pegar did not restore focus at the insertion caret")
            ctrlEnter(repeats = 5)
            await("one text submission") { transport.sentTexts.size == 1 && !state().sendPending }
            check(transport.sentTexts.single() == PASTED_TEXT + "\n") { "Ctrl+Enter changed the Unicode/newline content" }
            ctrlEnter(repeats = 5)
            settle()
            check(transport.sentTexts.size == 1) { "Autorepeat or a busy editor submitted twice" }
            transport.completeOutgoing()
            await("confirmed text clears the draft") { !state().busy && state().textDraft.isEmpty() }
            click("editor")
            ctrlEnter()
            settle()
            check(transport.sentTexts.size == 1) { "An empty draft was submitted" }
            check(clipboard.reads == 1) { "Keyboard input accessed the clipboard without Pegar" }
        }
        runCase("edit-during-transfer") {
            click("editor")
            moveCaretToEnd()
            ctrlEnter()
            await("submitted") { transport.sentTexts.size == 1 && !state().sendPending }
            press(Key.Enter)
            assertDraft(INITIAL_DRAFT + "\n", "Could not continue drafting during transfer")
            transport.completeOutgoing()
            await("late receipt") { !state().busy }
            assertDraft(INITIAL_DRAFT + "\n", "A receipt cleared a later edit")
            check(transport.sentTexts.single() == INITIAL_DRAFT)
        }
        if (points.has("result")) runCase("inspect-unconfirmed-without-resending") {
            click("editor")
            ctrlEnter()
            await("outgoing text") { transport.sentTexts.size == 1 && !state().sendPending }
            transport.loseConfirmation()
            await("unconfirmed result") { !state().busy && state().transfers.single().phase == DesktopFlashPhase.UNCONFIRMED }
            settle()
            fun corner(name: String): Int {
                snapshot(name)
                return javax.imageio.ImageIO.read(File(output, "$name-${points.width}x${points.height}.png")).getRGB(3, 3)
            }
            val normal = corner("unconfirmed")
            click("result")
            settle()
            check(corner("unconfirmed-details") != normal) { "The status shortcut did not open the details" }
            press(Key.Escape)
            settle()
            check(corner("unconfirmed-return") == normal) { "Escape failed to dismiss the details" }
            assertDraft(INITIAL_DRAFT, "Inspecting a transfer changed the draft")
            check(transport.sentTexts == listOf(INITIAL_DRAFT) && clipboard.reads == 0)
        }
        runCase("search-focus-and-escape") {
            receiveText()
            click("editor")
            moveCaretToEnd()
            press(Key.F, ctrl = true)
            typeText("contenido")
            snapshot("search-open")
            press(Key.Enter)
            assertDraft(INITIAL_DRAFT, "Search left keyboard input in the draft")
            press(Key.Escape)
            snapshot("search-closed")
            typeText("!")
            assertDraft(INITIAL_DRAFT + "!", "Escape did not restore the original editor after Ctrl+F")
            check(transport.sentTexts.isEmpty())
        }
        runCase("two-way-conversation") {
            val question = "¿Tienes la propuesta del taller?"
            val followUp = "Gracias, la reviso ahora."
            click("editor")
            press(Key.A, ctrl = true)
            typeText(question)
            assertDraft(question, "Typing changed accented characters")
            ctrlEnter()
            await("one delivery") { transport.sentTexts.singleOrNull() == question && !state().sendPending }
            transport.completeOutgoing()
            await("draft cleared on confirmation") { !state().busy && state().textDraft.isEmpty() }
            receiveText("Sí, acabo de añadir las fechas. Te paso las notas.")
            click("editor")
            typeText(followUp)
            val file = File(output, "fixtures/Notas del taller.txt").apply { writeText("Martes a las 10. Revisión del material.") }
            transport.receive(file)
            await("attachment in the conversation") { state().transfers.any { it.file == file && !it.busy } }
            receiveText("Nos vemos en la biblioteca a las cuatro 🙂")
            if (points.has("openChat")) click("openChat")
            settle()
            assertDraft(followUp, "A message or file overwrote the reply being written")
            check(state().transfers.count { it.outgoing } == 1 && transport.sentTexts.single() == question)
            check(clipboard.reads == 0 && clipboard.writes.isEmpty())
        }
        runCase("batch-completes-between-frames", initialDraft = "") {
            // The approval and progress panel shrink the list. Two quick confirmations
            // can grow it and insert two keyed rows together on the very next frame.
            click("paste")
            ctrlEnter()
            await("first outgoing message") { transport.sentTexts.size == 1 && !state().sendPending }
            transport.completeOutgoing()
            await("first message confirmed") { !state().busy && state().textDraft.isEmpty() }
            receiveText("Sí, seguimos aquí")
            val files = listOf("Notas.txt", "Datos.csv").map { name ->
                File(output, "fixtures/$name").apply { writeText("Archivo de prueba · $name") }
            }
            if (points.has("openChat")) click("openChat")
            submitBatch(files)
            check(state().selectedFiles == files)
            transport.completeBatch()
            await("both files confirmed") { !state().busy && state().selectedFiles.isEmpty() }
            settle()
            val entries = state().transfers
            check(entries.size == 4 && entries.all { it.phase == DesktopFlashPhase.COMPLETE })
            check(entries.takeLast(2).map { it.file } == files)
            check(firstVisibleId() == entries.last().id) { "Last attachment not visible after batch confirmation" }
            check(onEdt { !reading.list.canScrollBackward })
        }
        runCase("follow-latest-and-preserve-reading") {
            if (points.has("openChat")) click("openChat")
            repeat(10) { receiveText("Mensaje ${it + 1} · Avísame cuando llegues.") }
            settle()
            check(onEdt { !reading.list.canScrollBackward && reading.list.canScrollForward })
            check(firstVisibleId() == state().transfers.last().id) { "A new message did not stay in view" }
            snapshot("thread-live")
            onEdt { reading.list.requestScrollToItem(3) }
            settle()
            val anchor = firstVisibleId()
            check(anchor != state().transfers.last().id)
            receiveText("Mensaje 11 · Ya estoy aquí.")
            settle()
            check(firstVisibleId() == anchor) { "Reading was interrupted by an incoming message" }
            check(onEdt { reading.lastRead } != state().transfers.last().id)
            if (points.has("openChat")) {
                click("openChat")
                receiveText("Mensaje 12 · Te espero en la entrada.")
                click("openChat")
                settle()
                check(firstVisibleId() == anchor) { "Returning from the compact editor lost the reading position" }
            }
            snapshot("thread-new-while-reading")
            if (points.has("latest")) {
                click("latest")
                settle()
                check(firstVisibleId() == state().transfers.last().id && onEdt { !reading.list.canScrollBackward }) {
                    "Go to latest did not reveal the new message"
                }
            }
            assertDraft(INITIAL_DRAFT, "Reading the conversation changed the draft")
        }
        if (points.has("reply")) runCase("reply-keeps-content", selectPeer = false) {
            receiveText()
            if (points.has("openChat")) click("openChat")
            click("reply")
            check(state().selectedPeer == transport.peer)
            press(Key.Enter)
            assertDraft(INITIAL_DRAFT + "\n", "Reply did not return the caret to the draft")
            check(transport.sentTexts.isEmpty())
        }
        if (points.has("alternative") && points.has("move")) runCase("confirm-receiver-change") {
            transport.addAlternative()
            click("receiver")
            click("alternative")
            check(state().selectedPeer == transport.peer)
            snapshot("move-before-decision")
            press(Key.Escape)
            check(state().selectedPeer == transport.peer)
            assertDraft(INITIAL_DRAFT, "Cancelling a move cleared the draft")
            click("alternative")
            click("move")
            check(state().selectedPeer == transport.alternative)
            assertDraft(INITIAL_DRAFT, "Moving a draft changed its contents")
            check(transport.sentTexts.isEmpty())
        }
        if (points.has("move")) runCase("confirm-restarted-receiver") {
            val replacement = transport.restartPeer()
            await("new peer at the same address") { state().session.peers.singleOrNull() == replacement }
            check(state().selectedPeer == null)
            click("receiver")
            click("receiverChoice")
            snapshot("new-session-before-decision")
            press(Key.Escape)
            check(state().receiverSelection == transport.peer && state().selectedPeer == null)
            assertDraft(INITIAL_DRAFT, "Cancelling a session change cleared the draft")
            click("receiverChoice")
            click("move")
            check(state().selectedPeer == replacement)
            assertDraft(INITIAL_DRAFT, "Confirming a new session changed the draft")
            check(transport.sentTexts.isEmpty())
        }
        runCase("shortcut-without-receiver", selectPeer = false, hasReceiver = false) {
            click("editor")
            ctrlEnter(repeats = 4)
            settle()
            check(transport.sentTexts.isEmpty()) { "Text was sent without a receiver" }
            check(state().textDraft == INITIAL_DRAFT) { "Blocked shortcut changed the draft" }
            check(clipboard.reads == 0)
            if (points.has("quickIp")) {
                click("quickIp")
                typeText(transport.peer.address)
                check(transport.lookups.isEmpty()) { "Typing an address triggered discovery" }
                press(Key.Enter)
                await("search by IP without discovered peers") { transport.lookups.isNotEmpty() }
                press(Key.Escape)
                check(transport.lookups == listOf(transport.peer.address to transport.peer.port))
                check(state().selectedPeer == null && transport.sentTexts.isEmpty() && clipboard.reads == 0)
                assertDraft(INITIAL_DRAFT, "Searching by IP without peers changed the message")
            }
        }
        if (points.has("manual")) runCase("manual-ip-denied-and-retry", selectPeer = false) {
            transport.nextLookupFailure = "network_access_denied"
            click("receiver")
            click("manual")
            typeText(transport.peer.address)
            press(Key.Enter)
            await("local network restriction") { state().session.search?.failureCode == "network_access_denied" }
            snapshot("manual-denied")
            if (points.has("showIp")) {
                click("showIp")
                snapshot("manual-denied-receive")
                // Move on from the recovery action without choosing a device or losing the IP.
                press(Key.Escape)
                click("receiver")
                click("manual")
            }
            transport.nextLookupFailure = "discovery_failed"
            press(Key.NumPadEnter)
            await("a silent address replaces the earlier local denial") {
                state().session.search?.failureCode == "discovery_failed"
            }
            settle()
            snapshot("manual-no-reply")
            check(state().selectedPeer == null && transport.sentTexts.isEmpty())
            assertDraft(INITIAL_DRAFT, "A silent address changed the message")
            press(Key.Enter)
            await("new lookup after network access returns") {
                state().session.search?.let { it.phase == FlashSearchPhase.FOUND && it.failureCode == null } == true
            }
            settle()
            check(transport.lookups == List(3) { transport.peer.address to transport.peer.port })
            check(state().selectedPeer == null && transport.sentTexts.isEmpty() && clipboard.reads == 0)
            assertDraft(INITIAL_DRAFT, "A network failure or retry changed the message")
        }
        if (points.has("manual")) runCase("manual-ip-focus-and-escape", selectPeer = false) {
            click("receiver")
            click("manual")
            typeText(transport.peer.address)
            snapshot("manual-address")
            key(Key.Enter, KeyEventType.KeyUp)
            ctrlEnter()
            settle()
            check(transport.lookups.isEmpty()) { "Unpaired or modified Enter started discovery" }
            repeat(3) { key(Key.Enter, KeyEventType.KeyDown) }
            check(transport.lookups.isEmpty()) { "A held key started discovery" }
            key(Key.Enter, KeyEventType.KeyUp)
            await("one manual lookup") { transport.lookups.isNotEmpty() }
            settle()
            check(transport.lookups == listOf(transport.peer.address to transport.peer.port))
            snapshot("manual-result")
            press(Key.Escape)
            click("receiver")
            click("manual")
            press(Key.NumPadEnter)
            await("reuse address after Escape") { transport.lookups.size >= 2 }
            check(transport.lookups == List(2) { transport.peer.address to transport.peer.port })
            press(Key.Escape)
            check(state().selectedPeer == null && transport.sentTexts.isEmpty() && clipboard.reads == 0)
            assertDraft(INITIAL_DRAFT, "Looking up an IP changed the message")
        }
        runCase("selector-focus-and-escape", selectPeer = false) {
            click("editor")
            moveCaretToEnd()
            key(Key.CtrlLeft, KeyEventType.KeyDown, ctrl = true)
            key(Key.Enter, KeyEventType.KeyDown, ctrl = true)
            click("receiver")
            snapshot("selector-open-during-shortcut")
            key(Key.Enter, KeyEventType.KeyUp, ctrl = true)
            key(Key.CtrlLeft, KeyEventType.KeyUp)
            press(Key.Escape)
            settle()
            check(state().textDraft == INITIAL_DRAFT && state().selectedPeer == null) { "Escape changed the draft or receiver" }
            check(transport.sentTexts.isEmpty()) { "A shortcut completed after the editor lost focus" }
            click("receiver")
            click("receiverChoice")
            check(state().selectedPeer?.id == transport.peer.id) { "Receiver choice was not applied" }
            // Receiver selection restores focus. This edit proves it without an additional editor click.
            press(Key.Enter)
            assertDraft(INITIAL_DRAFT + "\n", "Receiver choice did not restore the editor's caret/focus")
            check(transport.sentTexts.isEmpty())
        }
        if (points.has("viewText") && points.has("copyText")) {
            runCase("expanded-text-copy") {
                receiveText()
                if (points.has("openChat")) click("openChat")
                snapshot("expanded-text-before-open")
                click("viewText")
                snapshot("expanded-text-before-copy")
                click("copyText")
                check(clipboard.writes.singleOrNull() == RECEIVED_TEXT) { "Copy did not preserve the complete received text" }
                check(clipboard.reads == 0) { "Copy read the clipboard" }
                press(Key.Escape)
                check(state().textDraft == INITIAL_DRAFT) { "Closing the text dialog changed the composer" }
            }
        } else {
            results += "SKIP expanded-text-copy: viewText and copyText points were not supplied"
        }
        File(output, "interaction-results.txt").writeText(
            "Production Compose UI, ${points.width}x${points.height}, density 1, font scale ${points.fontScale}; synthetic input/clipboard/transport; no OS input or network.\n" +
                results.joinToString("\n") + "\n"
        )
    }

    /** This intentionally parses only the documented flat numeric configuration, not arbitrary JSON. */
    private class Points(json: String) {
        val fontScale = Regex("\"fontScale\"\\s*:\\s*(\\d+(?:\\.\\d+)?)").find(json)?.groupValues?.get(1)?.toFloat() ?: 1f
        val width = Regex("\"width\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toInt() ?: 1160
        val height = Regex("\"height\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toInt() ?: 800
        private val points = Regex("\"([A-Za-z]+)\"\\s*:\\s*\\[\\s*(\\d+(?:\\.\\d+)?)\\s*,\\s*(\\d+(?:\\.\\d+)?)\\s*]")
            .findAll(json).associate { it.groupValues[1] to Offset(it.groupValues[2].toFloat(), it.groupValues[3].toFloat()) }
        init {
            require(width >= 800 && height >= 620) { "Use the supported desktop workspace dimensions" }
            require(fontScale in 1f..2f)
        }
        fun has(name: String) = points[name]?.let { it.x > 0 && it.y > 0 } == true
        fun required(name: String): Offset = checkNotNull(points[name]) { "Missing observed point: $name" }.also {
            require(it.x > 0 && it.x < width && it.y > 0 && it.y < height) { "Point $name is outside the scene or still a placeholder" }
        }
    }

    private class Fixture(
        private val output: File,
        private val points: Points,
        selectPeer: Boolean,
        hasReceiver: Boolean = true,
        initialDraft: String = INITIAL_DRAFT
    ) : AutoCloseable {
        val clipboard = MemoryClipboard()
        lateinit var reading: FlashReadingPosition
            private set
        lateinit var transport: MemoryTransport
            private set
        private val controller = onEdt {
            DesktopFlashController(File(output, "fixtures"), clipboard) { _, _, listener ->
                MemoryTransport(listener, hasReceiver).also { transport = it }
            }
        }
        private val scene: ImageComposeScene
        private var frame = 0L

        init {
            onEdt { controller.start("Qetara de ejemplo") }
            await("activation") { state().session.active }
            onEdt {
                if (selectPeer) controller.choosePeer(transport.peer)
                controller.updateTextDraft(initialDraft)
            }
            scene = onEdt {
                ImageComposeScene(points.width, points.height, density = Density(1f, points.fontScale)) {
                    MaterialTheme(colors = qetaraDesktopColors, typography = qetaraTypography, shapes = qetaraShapes) {
                        DesktopWorkspace(
                            state = DesktopDesignPreview.workspaceFixture(emptyList(), "flash-text")
                                .copy(flashActive = controller.state.session.active),
                            actions = DesktopDesignPreview.previewActions(), chatContent = {}, activityContent = {},
                            flashVisible = true,
                            flashContent = {
                                reading = rememberFlashReadingPosition(controller.state)
                                DesktopFlashPanel(
                                    controller, "Qetara de ejemplo", listOf("10.8.0.8", "192.168.1.10"), {}, {}, {},
                                    interfaceLabels = mapOf("10.8.0.8" to "VPN", "192.168.1.10" to "Wi-Fi"),
                                    reading = reading
                                )
                            }
                        )
                    }
                }
            }
            pump()
        }

        fun state(): DesktopFlashUiState = onEdt { controller.state }
        fun assertDraft(expected: String, description: String) {
            val actual = state().textDraft
            fun visible(value: String) = value.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n")
            check(actual == expected) { "$description; expected=\"${visible(expected)}\", actual=\"${visible(actual)}\"" }
        }
        fun moveCaretToEnd() {
            val original = state().textDraft
            // Compose Desktop 1.8.2's Windows key map does not bind Ctrl+End. Select all,
            // then collapse to the right edge using its supported SELECT_ALL/RIGHT_CHAR actions.
            press(Key.A, ctrl = true)
            press(Key.DirectionRight)
            assertDraft(original, "Moving the caret changed the draft")
        }
        private fun pump() = onEdt { repeat(4) { scene.render(++frame * 16_666_667L).close() } }
        fun click(name: String) {
            val position = points.required(name)
            onEdt {
                scene.sendPointerEvent(PointerEventType.Move, position)
                scene.sendPointerEvent(PointerEventType.Press, position)
                scene.sendPointerEvent(PointerEventType.Release, position)
            }
            pump()
        }
        fun typeText(value: String) {
            // TextField on desktop recognizes typed characters via the native KEY_TYPED event.
            onEdt {
                val source = java.awt.Canvas()
                for (c in value) {
                    val typed = AwtKeyEvent(source, AwtKeyEvent.KEY_TYPED, 0L, 0, AwtKeyEvent.VK_UNDEFINED, c)
                    scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.Unknown, c.code, nativeEvent = typed))
                }
            }
            pump()
        }
        fun key(key: Key, type: KeyEventType, ctrl: Boolean = false) {
            onEdt { scene.sendKeyEvent(KeyEvent(key, type, isCtrlPressed = ctrl)) }
            pump()
        }
        fun press(pressedKey: Key, ctrl: Boolean = false) {
            if (ctrl) key(Key.CtrlLeft, KeyEventType.KeyDown, ctrl = true)
            key(pressedKey, KeyEventType.KeyDown, ctrl)
            key(pressedKey, KeyEventType.KeyUp, ctrl)
            if (ctrl) key(Key.CtrlLeft, KeyEventType.KeyUp)
        }
        fun ctrlEnter(repeats: Int = 1) {
            val submittedBefore = transport.sentTexts.size
            key(Key.CtrlLeft, KeyEventType.KeyDown, ctrl = true)
            repeat(repeats) { key(Key.Enter, KeyEventType.KeyDown, ctrl = true) }
            settle()
            check(transport.sentTexts.size == submittedBefore) { "Ctrl+Enter submitted before release; held keys can repeat the action" }
            key(Key.Enter, KeyEventType.KeyUp, ctrl = true)
            key(Key.CtrlLeft, KeyEventType.KeyUp)
        }
        fun settle() {
            repeat(10) { Thread.sleep(10); pump() }
        }
        fun await(description: String, condition: () -> Boolean) {
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            while (!condition()) {
                check(System.nanoTime() < deadline) { "Timed out waiting for $description" }
                Thread.sleep(10)
            }
        }
        fun firstVisibleId() = onEdt {
            val list = reading.list
            list.layoutInfo.visibleItemsInfo.first { it.index == list.firstVisibleItemIndex }.key
        }
        fun submitBatch(files: List<File>) {
            onEdt { controller.chooseFiles(files) }
            settle()
            onEdt { controller.send() }
            await("visible batch in progress") { state().batchSending && !state().sendPending && state().transfers.any { it.busy } }
            settle()
        }
        fun receiveText(body: String = RECEIVED_TEXT) {
            transport.receive(FlashText.createFile(File(output, "fixtures"), body))
            await("received text") { state().transfers.any { it.textBody == body && !it.busy } }
            pump()
        }
        fun snapshot(name: String) {
            pump()
            val png = onEdt {
                scene.render(++frame * 16_666_667L).use { image ->
                    checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { it.bytes }
                }
            }
            File(output, "$name-${points.width}x${points.height}.png").writeBytes(png)
        }
        override fun close() = onEdt { scene.close(); controller.close() }
    }

    private class MemoryClipboard : DesktopFlashClipboard {
        var reads = 0
            private set
        val writes = mutableListOf<String>()
        override fun readText(): String { reads++; return PASTED_TEXT }
        override fun writeText(text: String) { writes += text }
    }

    private class MemoryTransport(private val listener: FlashListener, hasReceiver: Boolean) : DesktopFlashTransport {
        val peer = FlashPeer("preview-peer", "Equipo de ejemplo", "192.168.1.20", 8989, System.currentTimeMillis() + 1_800_000)
        private var active = FlashState(true, peer.expiresAtMs, "preview-local", peers = if (hasReceiver) listOf(peer) else emptyList())
        val alternative = peer.copy(id = "alternative", address = "192.168.1.21")
        fun restartPeer(): FlashPeer {
            val replacement = peer.copy(id = "new-session")
            active = active.copy(peers = listOf(replacement))
            listener.onState(active)
            return replacement
        }
        fun addAlternative() {
            active = active.copy(peers = listOf(peer, alternative))
            listener.onState(active)
        }
        val sentTexts = CopyOnWriteArrayList<String>()
        @Volatile private var outgoing: FlashOperation? = null
        override fun start() = listener.onState(active)
        override fun discover() = listener.onState(active)
        override fun stop() = listener.onState(FlashState())
        val lookups = CopyOnWriteArrayList<Pair<String, Int>>()
        @Volatile var nextLookupFailure: String? = null
        override fun discoverAt(address: String, port: Int) {
            lookups += address to port
            val failure = nextLookupFailure
            nextLookupFailure = null
            val search = if (failure != null) {
                FlashSearch(address, port, FlashSearchPhase.FAILED, failureCode = failure)
            } else FlashSearch(address, port, FlashSearchPhase.FOUND, peer.id)
            active = active.copy(search = search)
            listener.onState(active)
        }
        override fun approve(requestId: String, accepted: Boolean) = false
        override fun cancel(operationId: String) = false
        @Volatile private var batch = emptyList<FlashOperation>()
        override fun sendBatch(files: List<File>, peer: FlashPeer): String {
            if (files.size > 1) {
                batch = files.mapIndexed { i, f ->
                    FlashOperation("preview-item-$i", peer, f.name, f.length(), true, "preview-batch", i, files.size)
                }
                listener.onState(active.copy(operations = listOf(batch.first())))
                return batch.first().batchId
            }
            val file = files.single()
            val body = checkNotNull(FlashText.readReceived(file)) { "Expected a valid Flash text attachment" }
            sentTexts += body
            val operation = FlashOperation("preview-send-${sentTexts.size}", peer, file.name, file.length(), true)
            outgoing = operation
            listener.onState(active.copy(operations = listOf(operation)))
            listener.onProgress(FlashProgress(operation.id, operation.totalBytes / 2, operation.totalBytes, true))
            return operation.batchId
        }
        fun completeBatch() {
            check(batch.size == 2)
            batch.forEachIndexed { i, op ->
                if (i > 0) listener.onState(active.copy(operations = listOf(op)))
                listener.onCompleted(FlashCompleted(op.id, peer, op.fileName, true))
            }
            listener.onState(active)
            batch = emptyList()
        }
        fun loseConfirmation() {
            val operation = checkNotNull(outgoing)
            listener.onError(FlashError(operation.id, "unconfirmed", "Test interruption"))
            listener.onState(active)
            outgoing = null
        }
        fun completeOutgoing() {
            val operation = checkNotNull(outgoing)
            listener.onCompleted(FlashCompleted(operation.id, peer, operation.fileName, true))
            listener.onState(active)
            outgoing = null
        }
        private var receivedCount = 0
        fun receive(file: File) {
            val operation = FlashOperation("preview-received-text-${++receivedCount}", peer, file.name, file.length(), false)
            listener.onState(active.copy(operations = listOf(operation)))
            listener.onReceived(FlashReceived(operation.id, peer, file))
            listener.onCompleted(FlashCompleted(operation.id, peer, file.name, false))
            listener.onState(active)
        }
    }

    private fun <T> onEdt(action: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return action()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }
}
