package com.example.wifidrop.presentation

import com.example.wifidrop.ChatChannel
import com.example.wifidrop.ChatMessageScope
import com.example.wifidrop.LocalizedResourcesTest
import com.example.wifidrop.P2pMainTab
import com.example.wifidrop.R
import com.example.wifidrop.appString
import org.junit.Assert.*
import org.junit.Test

class P2pConversationFeedbackTest : LocalizedResourcesTest() {
    @Test fun manualPairingAndWaitingForApprovalAreStepsInEitherLanguage() {
        for (language in listOf("es", "en")) {
            useAppLocale(language)
            for ((code, id) in listOf(
                "emparejamiento_manual_requerido" to R.string.pr_error_manual_pairing,
                "secure_credentials_required" to R.string.pr_error_manual_pairing,
                "confirmacion_host_requerida" to R.string.pr_error_approval_required
            )) {
                val text = buildSessionSyncFailureStatus(code)
                assertEquals(appString(id), text)
                for (value in listOf(code, text)) {
                    assertFalse(isSessionSyncFailure(value))
                    assertFalse(isLikelyErrorMessage(value))
                    val presenter = P2pUiEffectsPresenter()
                    presenter.onTabVisible(P2pMainTab.CONNECTION)
                    assertNull(presenter.relaySyncStatus(value))
                    presenter.onTabVisible(P2pMainTab.SEND)
                    assertNull(presenter.relaySyncStatus(buildSyncStartStatus(manual = true)))
                    assertEquals(P2pFeedbackMessage(text), presenter.relaySyncStatus(value))
                }
            }
        }
    }

    @Test fun applyingLocallyHasOneVisibleResultAndRealFailuresRemainActionable() {
        val presenter = P2pUiEffectsPresenter()
        presenter.onTabVisible(P2pMainTab.CONNECTION)
        assertNull(presenter.relaySyncStatus(appString(R.string.pr_session_confirmed, "PC de prueba")))
        for (reason in listOf("auth_invalida", "sesion_expirada", "noise_key_mismatch", "timeout")) {
            val failure = buildSessionSyncFailureStatus(reason)
            assertTrue(isSessionSyncFailure(failure))
            assertEquals(P2pFeedbackMessage(failure, isError = true), presenter.relaySyncStatus(failure))
            assertNull(presenter.relaySyncStatus(failure))
            assertNull(presenter.relaySyncStatus(buildSyncStartStatus(manual = true)))
            assertTrue(presenter.relaySyncStatus(failure)!!.isError)
        }
    }

    @Test fun deliveryBubblesReplaceTransientProgressOnlyInTheVisibleChat() {
        for (language in listOf("es", "en")) {
            useAppLocale(language)
            for (resource in listOf(R.string.rt_message_sent_to, R.string.rt_message_received_from)) {
                val text = appString(resource, "PC")
                val effects = P2pUiEffectsPresenter()
                effects.onTabVisible(P2pMainTab.MESSAGES)
                assertTrue(isMessageTimelineStatus(text))
                assertNull(effects.relayMessageStatus(appString(R.string.rt_message_queued_for, "PC")))
                assertNull(effects.relayMessageStatus(text, ChatMessageScope.DIRECT))
                effects.onTabVisible(P2pMainTab.CHANNEL)
                assertNull(effects.relayMessageStatus(appString(R.string.rt_sending_message_to, "PC")))
                assertEquals(P2pFeedbackMessage(text), effects.relayMessageStatus(text, ChatMessageScope.DIRECT))
                assertNull(effects.relayMessageStatus(""))
                assertNull(effects.relayMessageStatus(text, ChatMessageScope.GLOBAL_LAN))
                val error = appString(R.string.rt_message_send_error, "Tiempo agotado")
                assertFalse(isMessageTimelineStatus(error))
                assertTrue(effects.relayMessageStatus(error, ChatMessageScope.GLOBAL_LAN)!!.isError)
            }
        }
    }

    @Test fun undoAnnouncesWhetherClearingDirectChatsOrTheChannel() {
        for (language in listOf("es", "en")) {
            useAppLocale(language)
            val direct = buildClearMessagesUndoPlan(ChatChannel.DIRECT)
            val channel = buildClearMessagesUndoPlan(ChatChannel.GLOBAL)
            assertNotEquals(channel.promptMessage, direct.promptMessage)
            assertTrue(direct.promptMessage.contains(appString(R.string.pr_direct_chat_scope)))
            assertTrue(channel.promptMessage.contains(appString(R.string.pr_channel_scope)))
            assertEquals(appString(R.string.pr_undo), direct.actionLabel)
        }
    }
}
