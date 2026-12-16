package com.example.wifidrop.presentation

import com.example.wifidrop.ConnectionMode
import com.example.wifidrop.LocalizedResourcesTest
import com.example.wifidrop.R
import com.example.wifidrop.appString
import org.junit.Assert.*
import org.junit.Test

class SessionCredentialInputTest : LocalizedResourcesTest() {
    private val target = P2pResolvedTarget("pc", "192.168.1.20", "PC", ConnectionMode.LAN)
    private val active = P2pSessionState("ABCD1234", "123456", 10000L, localDeviceIdShort = "qa",
        connectionNetworkKey = "lan", connectionTargetIp = target.ip, connectionTargetPeerId = target.peerId,
        credentialDraft = SessionCredentialDraft("ABC", "12"))
    private val english = "Qetara\nIP: 192.168.1.20\nPort: 8988\nCode: QETARA24\nPIN: 012345"
    private val spanish = "Qetara\r\nIP: 192.168.1.20\r\nPuerto: 8988\r\nCódigo: QETARA24\r\nPIN: 012345"
    private val prepared = SessionCredentialDraft("QETARA24", "012345")

    @Test fun pasteDesktopSessionInEitherLanguageStagesThePairButNeverAppliesIt() {
        for (clip in listOf(english, spanish, english.replace("\n", " "), spanish.replace("IP: 192.168.1.20\r\n", ""),
            english.replace("1.20", "1.020"), spanish.replace("QETARA24", "qetara24"))) {
            for (origin in listOf(SessionInput.CODE, SessionInput.PASTE)) {
                val result = active.editSessionInput(clip, origin)
                assertEquals(false, result.feedback?.isError)
                assertEquals(prepared, result.state.editorValues)
                assertEquals(active.token, result.state.token)
                assertEquals(active.pin, result.state.pin)
                assertNull(result.state.confirmation)
                assertEquals(active.connectionTargetIp, result.state.connectionTargetIp)
                assertFalse(result.feedback!!.message.contains(prepared.pin))
                assertFalse(checkNotNull(result.feedback).message.contains(prepared.token))
                assertNull(result.state.applyCredentialDraft(target, "lan", true, 1000L, 110L, "ok"))
                assertNull(result.state.applyCredentialDraft(target, "another", false, 1000L, 110L, "ok"))
                val accepted = checkNotNull(result.state.applyCredentialDraft(target, "lan", false, 1000L, 110L, "ok"))
                assertEquals(prepared, accepted.editorValues)
                assertNull(accepted.credentialDraft)
                assertEquals(target.ip, accepted.confirmation?.peerIp)
            }
        }
    }

    @Test fun invalidClipboardTextNeverTurnsIntoAnUnrelatedSessionCode() {
        val invalid = listOf("", "ABC", "A".repeat(33), "A".repeat(400), "abcd PIN: 012345",
            "my text", " QETÄRA24", "QETA-RA24", english + "\nPIN: 123456", "PC " + english,
            english.replace("8988", "10000"), spanish.replace("012345", "12345"),
            english.replace("Port", "Puerto"), english.replace("192.168.1.20", "127.0.0.1"),
            english.replace("192.168.1.20", "192.168.1.21"), spanish.replace("1.20", "1.300"),
            english.replace("QETARA24", "A".repeat(33)), english.replace("012345", "0123456"))
        for (text in invalid) {
            val result = active.editSessionInput(text, SessionInput.PASTE)
            assertSame(active, result.state)
            assertEquals(true, result.feedback?.isError)
            assertFalse(result.feedback!!.message.contains(prepared.pin))
        }
        assertSame(active, active.editSessionInput(english, SessionInput.PIN).state)
        val syncing = active.copy(syncing = true)
        assertSame(syncing, syncing.editSessionInput(english, SessionInput.PASTE).state)
    }

    @Test fun addressAndPortErrorsGiveSpecificInstructionsAndDoNotChangeTheTarget() {
        val wrong = active.editSessionInput(english.replace("1.20", "1.21"), SessionInput.PASTE)
        assertEquals(appString(R.string.session_clip_other_address, "192.168.1.21"), wrong.feedback?.message)
        val alternatePort = active.editSessionInput(english.replace("8988", "8990"), SessionInput.PASTE)
        assertEquals(appString(R.string.session_clip_port, 8988), alternatePort.feedback?.message)
        val unselected = active.copy(connectionTargetIp = null)
        val result = unselected.editSessionInput(english, SessionInput.PASTE)
        assertSame(unselected, result.state)
        assertEquals(appString(R.string.session_select_before_paste), result.feedback?.message)
    }

    @Test fun ordinaryTypingAndCodeOnlyPastePreserveTheOtherField() {
        assertEquals(SessionCredentialDraft("DEMO", "12"), active.editSessionInput(" demo ", SessionInput.PASTE).state.editorValues)
        assertEquals(SessionCredentialDraft("", "12"), active.editSessionInput("", SessionInput.CODE).state.editorValues)
        assertEquals(SessionCredentialDraft("A1", "12"), active.editSessionInput("a1", SessionInput.CODE).state.editorValues)
        assertEquals(SessionCredentialDraft("ABC", ""), active.editSessionInput("", SessionInput.PIN).state.editorValues)
        assertEquals(SessionCredentialDraft("ABC", "012345"), active.editSessionInput("012345", SessionInput.PIN).state.editorValues)
        for (raw in listOf("1234567", "123A", "1 2 3", "１２３４５６")) {
            assertSame(active, active.editSessionInput(raw, SessionInput.PIN).state)
        }
        for (raw in listOf("x".repeat(33), "QETARA!", "ß", english + " suffix")) {
            assertSame(active, active.editSessionInput(raw, SessionInput.CODE).state)
        }
    }
}
