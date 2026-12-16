package com.example.wifidrop

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.wifidrop.protocol.flash.FlashApproval
import com.example.wifidrop.protocol.flash.FlashPeer
import com.example.wifidrop.protocol.flash.FlashState
import com.example.wifidrop.protocol.flash.FLASH_TEXT_MAX_BYTES
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FlashAndroidPolicyTest : LocalizedResourcesTest() {
    private val peer = FlashPeer("peer-A", "Equipo A", "192.168.1.5", 8989, 5_000)
    private val request = FlashApproval("request-A", "operation-A", peer, "foto.png", 256,
        false, "1234 5678 9ABC DEF0", 2_000)

    @Test fun aNewDraftWithIdenticalContentSurvivesAnOlderReceipt() {
        val sent = FlashAndroidState(textDraft = "Hola", sendingText = true)
        val edited = sent.editDraft("Otro mensaje").editDraft("Hola")
        assertEquals("Hola", edited.completeTextDraft(sent.textDraft, sent.draftRevision).textDraft)
        assertEquals("", sent.editDraft("Hola").completeTextDraft(sent.textDraft, sent.draftRevision).textDraft)
    }

    @Test fun expandingAQueryDoesNotAdvertiseOtherActivityAsMatches() {
        val arrival = peer.copy(id = "another", label = "Equipo B")
        for (language in listOf("es", "en")) {
            useAppLocale(language)
            val label = flashScopeText(peer, false, "plan", 7, arrival).resolve()
            assertEquals(if (language == "es") "Buscar en todos los chats" else "Search all chats", label)
            assertEquals(flashText(R.string.flash_only_peer, peer.label), flashScopeText(peer, true, "plan", 0, null))
            assertEquals(flashText(R.string.flash_other_arrival, arrival.label), flashScopeText(peer, false, "", 7, arrival))
            assertEquals(flashText(R.string.flash_other_results, 7), flashScopeText(peer, false, " ", 7, null))
        }
    }

    @Test fun flashSearchUsesOnlyThisConversationAndSkipsTransportFileNames() {
        val laptop = peer.copy(label = "Portátil")
        val text = FlashAndroidResult("m", "hidden-wire-name.txt", FlashResultKind.RECEIVED,
            flashText(R.string.flash_text_received_verified), textBody = "Reunión a las dos", peer = laptop)
        val file = FlashAndroidResult("f", "Índice.pdf", FlashResultKind.RECEIVED,
            flashText(R.string.flash_received_verified), peer = laptop)
        val other = text.copy(id = "unrelated", peer = peer.copy(id = "other"))
        val visible = listOf(text, file, other).forDestination(laptop)
        assertEquals(listOf(text), visible.matchingFlashResults(" reunion "))
        assertEquals(listOf(file), visible.matchingFlashResults("INDICE"))
        assertEquals(visible, visible.matchingFlashResults("portatil"))
        assertEquals(visible, visible.matchingFlashResults("192.168.1.5"))
        assertTrue(visible.matchingFlashResults("hidden-wire-name").isEmpty())
        assertEquals(visible, visible.matchingFlashResults("  "))
    }

    @Test fun flashManualAddressAcceptsLocalDestinationsAndRejectsWildcardLoopbackAndInternet() {
        for (address in listOf("10.1.2.3", "172.16.0.1", "172.31.255.18", "192.168.1.20", "169.254.4.7")) {
            assertTrue(address, isFlashManualAddress(address))
        }
        for (address in listOf("127.0.0.1", "172.32.0.1", "10.300.0.1", "192.168.0", "0.0.0.0",
            "192.0.2.1", "224.0.0.1", "8.8.8.8", "example.org")) {
            assertFalse(address, isFlashManualAddress(address))
        }
    }

    @Test fun conversationsUseTheActivationAndEndpointEvenWhenNamesMatch() {
        val entries = listOf(peer, peer.copy(id = "other"), peer.copy(port = 8990),
            peer.copy(address = "192.168.1.6"), null).mapIndexed { i, destination ->
            FlashAndroidResult("result-$i", "message.txt", FlashResultKind.RECEIVED,
                flashText(R.string.flash_text_received_verified), textBody = "body-$i", peer = destination)
        }
        assertEquals(listOf(entries.first()), entries.forDestination(peer.copy(label = "nuevo", expiresAtMs = 8_000)))
        assertEquals(entries, entries.forDestination(null))
        assertTrue(entries.forDestination(peer.copy(id = "absent")).isEmpty())
    }

    @Test fun aDestinationChangeProtectsTextAndAttachmentsAndNeverSendsThem() {
        val other = peer.copy(id = "peer-B", address = "192.168.1.6")
        val base = FlashAndroidState(phase = FlashAndroidPhase.ACTIVE, selectedPeer = peer,
            engine = FlashState(active = true, expiresAtMs = 10_000, peers = listOf(peer, other)))
        for (draft in listOf(base.copy(textDraft = "  hola\n"), base.copy(selectedFiles = listOf(File("notes.txt"))))) {
            assertFalse(draft.needsDestinationConfirmation(peer))
            assertTrue(draft.needsDestinationConfirmation(other))
            assertSame(draft, draft.selectFlashDestination(other, 1_000))
            val changed = draft.selectFlashDestination(other, 1_000, confirmedFrom = peer)
            assertEquals(other, changed.selectedPeer)
            assertEquals(draft.textDraft, changed.textDraft)
            assertEquals(draft.selectedFiles, changed.selectedFiles)
            assertFalse(changed.sendingText)
            assertTrue(changed.engine!!.operations.isEmpty())
        }
        assertEquals(other, base.selectFlashDestination(other, 1_000).selectedPeer)
    }

    @Test fun restartRemembersWhoTheContentWasForButNeverSelectsOrSendsIt() {
        val replacement = peer.copy(id = "new-session")
        val base = FlashAndroidState(phase = FlashAndroidPhase.ACTIVE, selectedPeer = peer,
            engine = FlashState(active = true, expiresAtMs = 10_000, peers = listOf(replacement)))
        for (draft in listOf(base.editDraft(" Hola 🙂 "), base.copy(selectedFiles = listOf(File("notes.txt"))))) {
            val stopped = draft.releaseDestination().releaseDestination()
            assertNull(stopped.selectedPeer)
            assertEquals(peer, stopped.draftDestination)
            assertTrue(stopped.needsDestinationConfirmation(replacement))
            assertSame(stopped, stopped.selectFlashDestination(replacement, 1_000))
            assertSame(stopped, stopped.selectFlashDestination(replacement, 1_000, confirmedFrom = replacement))
            val ready = stopped.selectFlashDestination(replacement, 1_000, confirmedFrom = peer)
            assertNull(ready.retainedDestination)
            assertEquals(replacement, ready.selectedPeer)
            assertEquals(draft.textDraft, ready.textDraft)
            assertEquals(draft.selectedFiles, ready.selectedFiles)
            assertTrue(ready.engine!!.operations.isEmpty())
            assertFalse(ready.sendingText)
        }
    }

    @Test fun emptyingTheLastDraftForgetsTheOldRecipient() {
        val stopped = FlashAndroidState(selectedPeer = peer).editDraft("hola").releaseDestination()
        val empty = stopped.editDraft("")
        assertNull(empty.retainedDestination)
        assertNull(empty.editDraft("nuevo").draftDestination)
        assertNull(FlashAndroidState(selectedPeer = peer).releaseDestination().editDraft("nuevo").draftDestination)
        assertEquals(peer, stopped.copy(selectedFiles = listOf(File("notes.txt"))).editDraft("").draftDestination)
    }

    @Test fun aStaleReplyOrAnActiveApprovalCannotRetargetAnOutgoingDraft() {
        val other = peer.copy(id = "peer-B", address = "192.168.1.6")
        val snapshot = FlashState(active = true, expiresAtMs = 10_000, peers = listOf(peer, other))
        val state = FlashAndroidState(phase = FlashAndroidPhase.ACTIVE, selectedPeer = peer,
            engine = snapshot, textDraft = "Hola")
        assertEquals(peer, state.selectFlashDestination(other, 5_000, confirmedFrom = peer).selectedPeer)
        assertEquals(peer, state.selectFlashDestination(other.copy(port = 1234), 1_000, confirmedFrom = peer).selectedPeer)
        assertEquals(peer, state.copy(engine = snapshot.copy(approvals = listOf(request)))
            .selectFlashDestination(other, 1_000, confirmedFrom = peer).selectedPeer)
        assertEquals(peer, state.copy(sendingText = true).selectFlashDestination(other, 1_000, confirmedFrom = peer).selectedPeer)
    }

    @Test fun stoppedSessionRejectsCallbacksAndDoesNotRestoreApprovalOnNextActivation() {
        val fence = FlashAndroidSessionFence()
        val first = fence.activate()
        assertTrue(fence.accepts(first))
        fence.close()
        assertFalse(fence.accepts(first))
        val second = fence.activate()
        assertFalse(fence.accepts(first))
        assertTrue(fence.accepts(second))
    }

    @Test fun disappearingSelectedPeerNeverFallsBackToAnotherDevice() {
        val other = peer.copy(id = "peer-B", address = "192.168.1.6")
        assertNull(resolveSelectedFlashPeer(peer, listOf(other), 1_000))
    }

    @Test fun reusedAddressWithDifferentIdentityCannotReceiveSelectedFile() {
        assertNull(resolveSelectedFlashPeer(peer, listOf(peer.copy(id = "peer-B")), 1_000))
    }

    @Test fun changedEndpointRequiresExplicitSelectionEvenForSameIdentity() {
        assertNull(resolveSelectedFlashPeer(peer, listOf(peer.copy(address = "192.168.1.7")), 1_000))
        assertNull(resolveSelectedFlashPeer(peer, listOf(peer.copy(port = 8990)), 1_000))
        assertEquals(peer, resolveSelectedFlashPeer(peer, listOf(peer), 1_000))
    }

    @Test fun expiredDiscoveryCannotEnableSend() {
        assertNull(resolveSelectedFlashPeer(peer, listOf(peer), 5_000))
    }

    @Test fun savedNameIsNonblankAndFitsTheAdvertisedLabelWithoutSplittingEmoji() {
        assertNull(normalizedFlashLabel(" \u202e \u0001"))
        assertEquals("Notas de clase", normalizedFlashLabel("  Notas  \u202ede clase  "))
        assertEquals("A".repeat(59), normalizedFlashLabel("A".repeat(59) + "🙂"))
        assertEquals("A".repeat(58) + "🙂", normalizedFlashLabel("A".repeat(58) + "🙂"))
    }

    @Test fun filteringRecipientsDoesNotHideDuplicatesOrConfuseLabelsAndAddresses() {
        val first = KnownPeerSnapshot("a", "Laptop", "192.0.2.10", false, false, 1)
        val second = first.copy(id = "b", ip = "192.0.2.11")
        val many = listOf(first, second, first.copy(id = "c", label = "Tablet", ip = "192.0.2.12"))
        assertEquals(listOf(first, second), many.matchingChatRecipients(" LAPTOP "))
        assertEquals(listOf(second), many.matchingChatRecipients(".11"))
        assertEquals(many, many.matchingChatRecipients("  "))
        assertTrue(many.matchingChatRecipients(".13").isEmpty())
    }

    @Test fun aBlockedSocketDoesNotSuggestFixingTheFileOrBlameTheOtherDevice() {
        for (manual in listOf(false, true)) {
            assertEquals(R.string.flash_network_access_denied, flashSearchProblem("network_access_denied", manual))
            assertEquals(R.string.flash_network_unreachable, flashSearchProblem("network_unreachable", manual))
            assertEquals(R.string.flash_error_busy, flashSearchProblem("busy", manual))
        }
        assertEquals(R.string.flash_address_no_reply, flashSearchProblem("discovery_failed", true))
        assertEquals(R.string.flash_error_discovery, flashSearchProblem(null, false))
        assertEquals(R.string.flash_network_access_denied, flashTextErrorText("network_access_denied").resourceId)
        assertEquals(R.string.flash_network_unreachable, flashErrorText("network_unreachable").resourceId)
        assertTrue(flashErrorCopy("network_access_denied").contains("red local"))
        assertFalse(flashErrorCopy("network_access_denied").contains("archivo"))
    }

    @Test fun discoveryFailureDoesNotImplyATransferAndUnconfirmedDeliveryKeepsItsWarning() {
        val discovery = flashErrorCopy("discovery_failed")
        assertTrue(discovery.contains("buscar en la red local") && discovery.contains("dirección"))
        assertFalse(discovery.contains("transferencia") || discovery.contains("archivo"))
        val unconfirmed = flashErrorCopy("unconfirmed")
        assertTrue(unconfirmed.contains("Comprueba en el otro equipo si el archivo llegó antes de volver a enviarlo"))
    }

    @Test fun aMissingFinalConfirmationPreservesTheOutgoingMessageAndWarnsBeforeRetry() {
        val body = "Revisa si llegó antes de repetir 🙂"
        val copy = flashTextErrorText("unconfirmed")
        val result = recordFlashFailure(emptyList(), "pending", "message.txt", copy, false,
            textBody = body, peer = peer, outgoing = true, unconfirmed = true).single()
        assertEquals(body, result.textBody)
        assertEquals(peer, result.peer)
        assertTrue(result.confirmationIssue && result.outgoing)
        assertEquals(FlashResultKind.FAILED, result.kind)
        assertEquals(R.string.flash_text_error_unconfirmed, result.detailText.resourceId)
    }

    @Test fun retainedSessionAndReceiptUseTheCurrentLanguage() {
        val state = FlashAndroidState(statusText = flashPlural(R.plurals.flash_files_delivered, 2, 2))
        val received = FlashAndroidResult("operation-A", "foto.png", FlashResultKind.RECEIVED,
            flashText(R.string.flash_received_verified), File("kept-photo.png"))
        val result = recordFlashFailure(listOf(received), "operation-A", "foto.png",
            flashErrorText("unconfirmed"), false).single()

        assertEquals("2 archivos entregados y confirmados.", state.status)
        assertEquals("Archivo recibido y verificado. No se pudo confirmar la entrega al otro equipo.", result.detail)
        useAppLocale("en")
        assertEquals("2 files delivered and confirmed.", state.status)
        assertEquals("File received and verified. Could not confirm delivery to the other device.", result.detail)
        assertEquals("foto.png", result.fileName)
        assertEquals(received.file, result.file)
        assertEquals("1 file ready to send", flashPlural(R.plurals.flash_files_ready_to_send, 1, 1).resolve())
    }

    @Test fun approvalRequiresCurrentRequestActiveSessionAndUnexpiredDeadline() {
        assertTrue(canAnswerFlashApproval(true, "request-A", listOf(request), 1_999))
        assertFalse(canAnswerFlashApproval(true, "request-A", listOf(request), 2_000))
        assertFalse(canAnswerFlashApproval(false, "request-A", listOf(request), 1_000))
        assertFalse(canAnswerFlashApproval(true, "old-request", listOf(request), 1_000))
        assertFalse(canAnswerFlashApproval(true, "request-A", emptyList(), 1_000))
    }

    @Test fun ackFailurePreservesVerifiedFileAndPublishedDownload() {
        val received = FlashAndroidResult("operation-A", "foto.png", FlashResultKind.RECEIVED,
            "Guardado", File("kept-photo.png"), "content://downloads/42")
        val result = recordFlashFailure(listOf(received), "operation-A", "foto.png", "Conexión interrumpida", false).single()
        assertEquals(FlashResultKind.RECEIVED, result.kind)
        assertEquals(received.file, result.file)
        assertEquals(received.downloadUri, result.downloadUri)
        assertTrue(result.confirmationIssue)
    }

    @Test fun cancellingAfterReceiveCannotDeleteACompletedReceipt() {
        val received = FlashAndroidResult("operation-A", "foto.png", FlashResultKind.RECEIVED,
            "Recibido", File("kept-photo.png"))
        val result = recordFlashFailure(listOf(received), "operation-A", "foto.png", "Cancelado", true).single()
        assertEquals(received.file, result.file)
        assertEquals(FlashResultKind.RECEIVED, result.kind)
    }

    @Test fun failureBeforePublicationNeverClaimsAReceivedFile() {
        val failure = recordFlashFailure(emptyList(), "operation-A", "foto.png", "Sin conexión", false).single()
        assertEquals(FlashResultKind.FAILED, failure.kind)
        assertNull(failure.file)
        assertNull(failure.downloadUri)
        val cancelled = recordFlashFailure(listOf(failure), "operation-A", "foto.png", "Cancelado", true)
        assertEquals(1, cancelled.size)
        assertEquals(FlashResultKind.CANCELLED, cancelled.single().kind)
    }

    @Test fun cancellationBetweenBatchFilesCannotReplaceAConfirmedDelivery() {
        val delivered = FlashAndroidResult("operation-A", "first.txt", FlashResultKind.DELIVERED, "Confirmado")
        assertEquals(listOf(delivered), recordFlashFailure(listOf(delivered), "operation-A", "first.txt", "Cancelado", true))
        assertEquals(listOf(delivered), recordFlashFailure(listOf(delivered), "operation-A", "first.txt", "Conexión interrumpida", false))
    }

    @Test fun textReceiptConsumesOnlyTheMatchingDraft() {
        val body = "  Hola,\n你好 👋  "
        val unchangedDraft = FlashAndroidState(textDraft = body, sendingText = true).completeTextDraft(body, 0)
        assertEquals("", unchangedDraft.textDraft)
        assertFalse(unchangedDraft.sendingText)
        val editedDraft = FlashAndroidState(textDraft = "otro texto", sendingText = true).completeTextDraft(body, 0)
        assertEquals("otro texto", editedDraft.textDraft)
        assertFalse(editedDraft.sendingText)
    }

    @Test fun textAckFailurePreservesExactVerifiedBodyAndDoesNotClaimDelivery() {
        val body = "  Hola,\r\n你好 👋  "
        val received = FlashAndroidResult("message-A", "message.txt", FlashResultKind.RECEIVED,
            "Recibido", file = File("kept-message.txt"), textBody = body)
        val result = recordFlashFailure(listOf(received), "message-A", "message.txt", "Sin confirmación", false).single()
        assertEquals(FlashResultKind.RECEIVED, result.kind)
        assertEquals(body, result.textBody)
        assertTrue(result.confirmationIssue)
        assertTrue(result.detail.startsWith("Texto recibido y verificado."))
    }

    @Test fun retainedTextReceiptAndFailureFollowLanguageWithoutChangingBody() {
        val body = "  Hola,\r\n你好 👋  "
        val received = FlashAndroidResult("text-A", "message.txt", FlashResultKind.RECEIVED,
            flashText(R.string.flash_text_received_verified), textBody = body)
        val result = recordFlashFailure(listOf(received), received.id, received.fileName,
            flashTextErrorText("unconfirmed"), false).single()
        val status = FlashAndroidState(statusText = flashTextErrorText("rejected"), textDraft = body)

        assertTrue(result.detail.startsWith("Texto recibido y verificado."))
        assertTrue(status.status.contains("El texto sigue en el borrador."))
        useAppLocale("en")
        assertEquals("Text received and verified. Could not confirm delivery to the other device.", result.detail)
        assertTrue(status.status.contains("The text is still in your draft."))
        assertEquals(body, result.textBody)
        assertEquals(body, status.textDraft)
        assertTrue(result.confirmationIssue)
        assertEquals(FlashResultKind.RECEIVED, result.kind)
    }

    @Test fun retainedRejectedEditsFollowLanguageAndPreserveSelection() {
        val current = TextFieldValue("Conservar", TextRange(2, 5))
        val oversized = pasteFlashText(current, "x".repeat(FLASH_TEXT_MAX_BYTES + 1))
        val malformed = acceptFlashTextEdit(current, TextFieldValue("\uD800"))

        assertTrue(oversized.error!!.contains("El borrador no cambió."))
        assertTrue(malformed.error!!.contains("caracteres Unicode no válidos"))
        useAppLocale("en")
        assertEquals("Text cannot exceed 16 KiB (16,384 bytes). Your draft was not changed.", oversized.error)
        assertEquals("The text contains invalid Unicode characters. Your draft was not changed.", malformed.error)
        assertEquals(current, oversized.value)
        assertEquals(current, malformed.value)
    }

    @Test fun failedTextRetainsBodyWithinExistingResultLimit() {
        val previous = (1..20).map {
            FlashAndroidResult("text-$it", "message.txt", FlashResultKind.RECEIVED, "Recibido", textBody = "Texto $it")
        }
        val updated = recordFlashFailure(previous, "failed-text", "message.txt", "Sin conexión", false, textBody = "  exacto\n")
        assertEquals(20, updated.size)
        assertEquals(FlashResultKind.FAILED, updated.first().kind)
        assertEquals("  exacto\n", updated.first().textBody)
        assertFalse(updated.any { it.id == "text-20" })
    }

    @Test fun oversizePastePreservesDraftAndSelectionWithoutTruncation() {
        val current = TextFieldValue("Un borrador", TextRange(3, 7))
        val result = pasteFlashText(current, "x".repeat(FLASH_TEXT_MAX_BYTES + 1))
        assertEquals(current, result.value)
        assertNotNull(result.error)
        assertTrue(result.error!!.contains("El borrador no cambió"))
    }

    @Test fun pasteValidatesCombinedUtf8SizeBeforeAcceptingIt() {
        val current = TextFieldValue("é".repeat(FLASH_TEXT_MAX_BYTES / 2), TextRange(0))
        val result = pasteFlashText(current, "a")
        assertEquals(current, result.value)
        assertNotNull(result.error)
    }

    @Test fun malformedUnicodeAndOversizeTypedEditPreservePreviousCursor() {
        val current = TextFieldValue("Conservar", TextRange(2))
        val malformed = acceptFlashTextEdit(current, TextFieldValue("\uD800"))
        assertEquals(current, malformed.value)
        assertNotNull(malformed.error)
        val oversized = acceptFlashTextEdit(current, TextFieldValue("é".repeat(FLASH_TEXT_MAX_BYTES)))
        assertEquals(current, oversized.value)
        assertNotNull(oversized.error)
    }

    @Test fun validPasteReplacesOnlySelectedRangeAndPreservesExactText() {
        val current = TextFieldValue("Inicio FIN final", TextRange(7, 10))
        val pasted = "  你好 👋\r\n"
        val result = pasteFlashText(current, pasted)
        assertNull(result.error)
        assertEquals("Inicio " + pasted + " final", result.value.text)
        assertEquals(TextRange(7 + pasted.length), result.value.selection)
    }
}
