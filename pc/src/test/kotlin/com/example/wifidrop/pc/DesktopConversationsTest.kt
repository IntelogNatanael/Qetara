package com.example.wifidrop.pc

import kotlin.test.*

class DesktopConversationsTest {
    @get:org.junit.Rule val language = desktopTestLanguage("es-PE")

    @Test
    fun closingProtectsUnsentTextFromAllConversationsButNotAlreadyDeliveredDrafts() {
        val drafts = DesktopConversationDrafts()
        val unassigned = desktopConversationKey(DesktopChatScope.DIRECT)
        val assigned = desktopConversationKey(DesktopChatScope.DIRECT, peerId = "one")
        val channel = desktopConversationKey(DesktopChatScope.GLOBAL_LAN)
        drafts.save(unassigned, DesktopChatDraft("Hola"))
        assertTrue(drafts.hasUnsentText)
        drafts.save(assigned, drafts.takeUnassigned())
        assertEquals(DesktopChatDraft(), drafts.restore(unassigned))
        drafts.save(channel, DesktopChatDraft("Aviso"))
        drafts.acknowledge(assigned, "Hola", null)
        assertTrue(drafts.hasUnsentText)
        drafts.acknowledge(channel, "Aviso", null)
        assertFalse(drafts.hasUnsentText)
        drafts.save(assigned, DesktopChatDraft("  ", "existing.txt"))
        assertFalse(drafts.hasUnsentText)
    }
    @Test
    fun draftsAndAttachmentsRemainWithTheirRecipient() {
        val drafts = DesktopConversationDrafts()
        val alice = desktopConversationKey(DesktopChatScope.DIRECT, "192.168.1.4")
        val bob = desktopConversationKey(DesktopChatScope.DIRECT, "192.168.1.5")
        val channel = desktopConversationKey(DesktopChatScope.GLOBAL_LAN)
        drafts.save(alice, DesktopChatDraft("Solo para Alice", "C:/privado.pdf"))
        drafts.save(bob, DesktopChatDraft("Para Bob"))
        drafts.save(channel, DesktopChatDraft("Para el canal", "C:/publico.pdf"))
        assertEquals(DesktopChatDraft("Solo para Alice", "C:/privado.pdf"), drafts.restore(alice))
        assertEquals("", drafts.restore(bob).attachmentPath)
        assertEquals("C:/publico.pdf", drafts.restore(channel).attachmentPath)
    }

    @Test
    fun acknowledgingOneConversationDoesNotClearAnother() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Enviado", "C:/first.pdf"))
        drafts.save("bob", DesktopChatDraft("Todavía escribiendo", "C:/second.pdf"))
        drafts.acknowledge("alice", "Enviado", "C:/first.pdf")
        assertEquals(DesktopChatDraft(), drafts.restore("alice"))
        assertEquals(DesktopChatDraft("Todavía escribiendo", "C:/second.pdf"), drafts.restore("bob"))
    }

    @Test
    fun textEditedDuringSendSurvivesItsAcknowledgement() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Un mensaje nuevo", "C:/nuevo.pdf"))
        drafts.acknowledge("alice", "Un mensaje anterior", "C:/anterior.pdf")
        assertEquals(DesktopChatDraft("Un mensaje nuevo", "C:/nuevo.pdf"), drafts.restore("alice"))
    }

    @Test
    fun editingBackToTheSentTextStillPreservesTheNextDraft() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Otra vez"))
        val sending = drafts.snapshot("alice")
        drafts.save("alice", DesktopChatDraft("Editando"))
        drafts.save("alice", DesktopChatDraft("Otra vez"))
        drafts.acknowledge("alice", "Otra vez", null, sending)
        assertEquals("Otra vez", drafts.restore("alice").text)
    }

    @Test
    fun reselectingTheSameAttachmentKeepsItForTheNextSend() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Texto", "C:/file.pdf"))
        val sending = drafts.snapshot("alice")
        drafts.save("alice", sending.draft, attachmentSelected = true)
        drafts.acknowledgeDelivery("alice", setOf("alice"), setOf("alice"), setOf("alice"),
            "Texto", "C:/file.pdf", sending)
        assertEquals(DesktopChatDraft(attachmentPath = "C:/file.pdf"), drafts.restore("alice"))
    }

    @Test
    fun unchangedSnapshotClearsOnlyTheAcknowledgedComponent() {
        val drafts = DesktopConversationDrafts()
        drafts.save("channel", DesktopChatDraft("Texto", "C:/file.pdf"))
        val sending = drafts.snapshot("channel")
        drafts.save("channel", sending.draft)
        drafts.acknowledgeDelivery("channel", setOf("alice", "bob"), setOf("alice", "bob"), setOf("alice"),
            "Texto", "C:/file.pdf", sending)
        assertEquals(DesktopChatDraft(attachmentPath = "C:/file.pdf"), drafts.restore("channel"))
    }

    @Test
    fun clearedAndRecreatedDraftDoesNotReuseTheOldRevision() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Texto", "C:/file.pdf"))
        val sending = drafts.snapshot("alice")
        drafts.save("alice", DesktopChatDraft())
        drafts.save("alice", sending.draft)
        drafts.acknowledge("alice", "Texto", "C:/file.pdf", sending)
        assertEquals(sending.draft, drafts.restore("alice"))
    }

    @Test
    fun explicitOfflineRecipientNeverFallsBackToSomeoneElse() {
        val bob = peer("192.168.1.5", true).copy(id = "bob-device")
        val alice = peer("192.168.1.4", false).copy(id = "alice-device")
        assertNull(desktopDirectConversationTarget(listOf(bob), alice))
        assertNull(desktopDirectConversationTarget(listOf(bob), null))
        assertEquals(bob, desktopDirectConversationTarget(listOf(bob), bob))
    }

    @Test
    fun offlineConversationRemainsReadableWithoutBecomingASendTarget() {
        val message = DesktopChatEntry("12:00", DesktopChatScope.DIRECT, DesktopChatDirection.INCOMING, "Alice", "192.168.1.4", "Nos vemos")
        val conversations = desktopConversationPeers(listOf(peer("192.168.1.5", true)), listOf(message))
        val alice = conversations.single { it.ip == "192.168.1.4" }
        assertEquals("Alice", alice.label)
        assertFalse(alice.sessionActive)
        assertNull(desktopDirectConversationTarget(conversations, alice))
    }

    @Test
    fun disconnectedPeerWithAnUnsentDraftRemainsSelectable() {
        val alice = peer("192.168.1.4", true).copy(id = "alice-device")
        val conversations = desktopConversationPeers(emptyList(), emptyList(), listOf(alice))
        assertEquals("alice-device", conversations.single().id)
        assertFalse(conversations.single().sessionActive)
        assertNull(desktopDirectConversationTarget(emptyList(), alice))
    }

    @Test
    fun reusedAddressNeverChangesTheDraftRecipient() {
        val alice = peer("192.168.1.4", true).copy(id = "alice-device", label = "Alice")
        val bob = alice.copy(id = "bob-device", label = "Bob")
        val drafts = DesktopConversationDrafts()
        drafts.save(desktopConversationKey(alice), DesktopChatDraft("Privado para Alice"))
        val conversations = desktopConversationPeers(listOf(bob), emptyList(), listOf(alice))
        assertEquals(2, conversations.size)
        assertNull(desktopDirectConversationTarget(listOf(bob), alice))
        assertFalse(conversations.single { it.id == alice.id }.sessionActive)
        assertEquals(DesktopChatDraft(), drafts.restore(desktopConversationKey(bob)))
        assertEquals("Privado para Alice", drafts.restore(desktopConversationKey(alice)).text)
    }

    @Test
    fun sameIdentityAtANewAddressKeepsItsDraftAndUsesItsNewRoute() {
        val alice = peer("192.168.1.4", true).copy(id = "alice-device")
        val moved = alice.copy(ip = "192.168.1.9")
        assertEquals(desktopConversationKey(alice), desktopConversationKey(moved))
        assertEquals(moved, desktopDirectConversationTarget(listOf(moved), alice))
        assertEquals(listOf(moved), desktopConversationPeers(listOf(moved), emptyList(), listOf(alice)))
    }

    @Test
    fun addressReassignmentRemovesTheOldRouteAsWellAsTheOldOccupant() {
        val alice = peer("192.168.1.4", true).copy(id = "alice-device")
        val bob = peer("192.168.1.5", true).copy(id = "bob-device")
        val movedBob = bob.copy(ip = alice.ip)
        val updated = desktopUpsertLanPeer(listOf(alice, bob), movedBob)
        assertEquals(listOf(movedBob), updated)
        assertNull(desktopDirectConversationTarget(updated, alice))
        assertEquals(movedBob, desktopDirectConversationTarget(updated, bob))
    }

    @Test
    fun addressOnlyHistoryIsNeverAssignedToANewlyDiscoveredIdentity() {
        val old = peer("192.168.1.4", false)
        val discovered = old.copy(id = "alice-device", sessionActive = true)
        val legacy = DesktopChatEntry("12:00", DesktopChatScope.DIRECT, DesktopChatDirection.INCOMING,
            "Equipo anterior", old.ip, "Mensaje anterior")
        val fresh = legacy.copy(message = "Mensaje identificado", peerId = discovered.id)
        val conversations = desktopConversationPeers(listOf(discovered), listOf(legacy, fresh))
        assertEquals(2, conversations.size)
        assertNull(desktopDirectConversationTarget(listOf(discovered), old))
        assertEquals(listOf(legacy), desktopMessagesForPeer(listOf(legacy, fresh), DesktopChatScope.DIRECT, old.ip))
        assertEquals(listOf(fresh), desktopMessagesForPeer(listOf(legacy, fresh), DesktopChatScope.DIRECT, discovered.ip, discovered.id))
    }

    @Test
    fun messagesFollowTheIdentityAcrossAddressChangesAndStaySeparateOnReuse() {
        val aliceMessage = DesktopChatEntry("12:00", DesktopChatScope.DIRECT, DesktopChatDirection.INCOMING,
            "Alice", "192.168.1.4", "Para Alice", peerId = "alice-device")
        val bobMessage = aliceMessage.copy(peerLabel = "Bob", message = "Para Bob", peerId = "bob-device")
        val all = listOf(aliceMessage, bobMessage)
        assertEquals(listOf(aliceMessage), desktopMessagesForPeer(all, DesktopChatScope.DIRECT, "192.168.1.9", "alice-device"))
        assertEquals(listOf(bobMessage), desktopMessagesForPeer(all, DesktopChatScope.DIRECT, "192.168.1.4", "bob-device"))
    }

    @Test
    fun draftMemoryIsBounded() {
        val drafts = DesktopConversationDrafts(capacity = 2)
        drafts.save("old", DesktopChatDraft("old"))
        drafts.save("recent", DesktopChatDraft("recent"))
        drafts.save("new", DesktopChatDraft("new"))
        assertEquals(DesktopChatDraft(), drafts.restore("old"))
        assertEquals("new", drafts.restore("new").text)
    }

    @Test
    fun partialRecipientsKeepOnlyTheContentStillMissingConfirmation() {
        val drafts = DesktopConversationDrafts()
        drafts.save("channel", DesktopChatDraft("Message", "C:/file.pdf"))
        drafts.acknowledgeDelivery("channel", setOf("alice", "bob"), setOf("alice", "bob"), setOf("alice"), "Message", "C:/file.pdf")
        assertEquals(DesktopChatDraft(attachmentPath = "C:/file.pdf"), drafts.restore("channel"))
        drafts.acknowledgeDelivery("channel", setOf("alice", "bob"), emptySet(), setOf("alice", "bob"), null, "C:/file.pdf")
        assertEquals(DesktopChatDraft(), drafts.restore("channel"))
    }

    @Test
    fun equalRecipientCountsDoNotAcknowledgeDifferentRecipientsOrNewEdits() {
        val drafts = DesktopConversationDrafts()
        drafts.save("alice", DesktopChatDraft("Original", "C:/original.pdf"))
        drafts.acknowledgeDelivery("alice", setOf("alice"), setOf("bob"), setOf("bob"), "Original", "C:/original.pdf")
        assertEquals(DesktopChatDraft("Original", "C:/original.pdf"), drafts.restore("alice"))
        drafts.save("alice", DesktopChatDraft("New paragraph\nStill editing", "C:/new.pdf"))
        drafts.save("bob", DesktopChatDraft("Private to Bob", "C:/bob.pdf"))
        drafts.acknowledgeDelivery("alice", setOf("alice"), setOf("alice"), setOf("alice"), "Original", "C:/original.pdf")
        assertEquals(DesktopChatDraft("New paragraph\nStill editing", "C:/new.pdf"), drafts.restore("alice"))
        assertEquals(DesktopChatDraft("Private to Bob", "C:/bob.pdf"), drafts.restore("bob"))
    }

    @Test
    fun lateFailureIsAttributedToTheSenderConversationWithoutFailingTheVisibleDraft() {
        val alice = desktopConversationKey(DesktopChatScope.DIRECT, "192.168.1.4")
        val bob = desktopConversationKey(DesktopChatScope.DIRECT, "192.168.1.5")
        val elsewhere = desktopChatCompletionFeedback(alice, bob, "Alice", DesktopTaskPhase.ERROR, "No se pudo enviar.")
        assertEquals(DesktopTaskPhase.IDLE, elsewhere.phase)
        assertEquals("Escribe un mensaje para este equipo.", elsewhere.status)
        assertEquals("Alice: No se pudo enviar.", elsewhere.notice)
        val original = desktopChatCompletionFeedback(alice, alice, "Alice", DesktopTaskPhase.ERROR, "No se pudo enviar.")
        assertEquals(DesktopTaskPhase.ERROR, original.phase)
        assertEquals("No se pudo enviar.", original.status)
        assertNull(original.notice)
    }

    @Test
    fun backgroundChannelActivityDoesNotReplaceAnActiveSendStatus() {
        val channel = desktopConversationKey(DesktopChatScope.GLOBAL_LAN)
        val alice = desktopConversationKey(DesktopChatScope.DIRECT, "192.168.1.4", "alice-device")
        val duringSend = desktopChatActivityFeedback(channel, channel, true, "Solicitud aceptada.")
        val elsewhere = desktopChatActivityFeedback(channel, alice, false, "Solicitud aceptada.")
        assertEquals("Solicitud aceptada.", duringSend.notice)
        assertEquals("Solicitud aceptada.", elsewhere.notice)
        val visible = desktopChatActivityFeedback(channel, channel, false, "Solicitud aceptada.")
        assertNull(visible.notice)
        assertEquals("Solicitud aceptada.", visible.status)
    }

    private fun peer(ip: String, active: Boolean) =
        DesktopLanPeer(ip, ip, ip, active, false, false, 0L)
}
