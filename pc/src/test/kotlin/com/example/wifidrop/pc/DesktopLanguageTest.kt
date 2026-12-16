package com.example.wifidrop.pc

import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.rules.TestRule
import org.junit.runners.model.Statement

/** Scope assertions about literal UI strings to that language, independent of the build host. */
internal fun desktopTestLanguage(tag: String) = TestRule { base, _ ->
    object : Statement() {
        override fun evaluate() {
            val original = Locale.getDefault()
            val display = Locale.getDefault(Locale.Category.DISPLAY)
            val format = Locale.getDefault(Locale.Category.FORMAT)
            try {
                Locale.setDefault(Locale.forLanguageTag(tag))
                base.evaluate()
            } finally {
                Locale.setDefault(original)
                Locale.setDefault(Locale.Category.DISPLAY, display)
                Locale.setDefault(Locale.Category.FORMAT, format)
            }
        }
    }
}

class DesktopLanguageTest {
    @get:org.junit.Rule val language = desktopTestLanguage("en-US")

    @Test fun navigationErrorsAndFlashUseTheSameLanguage() {
        val problem = DesktopSelectedFileProblem.MISSING
        val chat = WorkspaceTab.CHAT
        val flash = flashFailureText("peer_changed")
        assertEquals(listOf("Share", "Receive", "Messages", "Activity", "Settings"), WorkspaceTab.entries.map { it.label })
        assertEquals("No longer available", problem.description)
        assertTrue(flash.resolve().contains("session changed"))
        assertTrue(actionableDesktopError(NoRouteToHostException()).contains("local network"))
        Locale.setDefault(Locale.forLanguageTag("es-PE"))
        assertEquals("Mensajes", chat.title)
        assertEquals("Ya no está disponible", problem.description)
        assertTrue(flash.resolve().contains("cambió"))
        assertTrue(actionableDesktopError(NoRouteToHostException()).contains("red local"))
    }

    @Test fun copiedSessionKeepsTheValuesAndOmitsUnselectedAddresses() {
        assertEquals("Qetara\nIP: 192.0.2.10\nPort: 8988\nCode: QETARA24\nPIN: 012345",
            desktopConnectionSessionDetails("192.0.2.10", "8988", "QETARA24", "012345"))
        assertEquals("Qetara\nPort: 8988\nCode: QETARA24\nPIN: 012345",
            desktopConnectionSessionDetails(null, "8988", "QETARA24", "012345"))
    }

    @Test fun messagesAndFilesHaveDifferentRecoveryInstructions() {
        val error = SocketTimeoutException()
        assertFalse(actionableDesktopError(error).contains("resume"))
        assertTrue(actionableDesktopSendError(error).contains("resume"))
        val failure = DesktopDeliveryFailure("192.0.2.10", "message", "Retry at 10:15")
        assertEquals("192.0.2.10 · message · Retry at 10:15", failure.logLine())
        assertEquals("Retry at 10:15", failure.reason)
        assertTrue(desktopMessageIssue("a".repeat(2001))!!.contains("1 character over"))
        assertTrue(desktopMessageIssue("a".repeat(2002))!!.contains("2 characters over"))
    }

    @Test fun deviceCountsAndFallbackLanguageAgreeAcrossPanels() {
        assertEquals("1 device", desktopDeviceCount(1))
        assertEquals("0 devices", desktopDeviceCount(0))
        Locale.setDefault(Locale.forLanguageTag("es-MX"))
        assertEquals("1 equipo", desktopDeviceCount(1))
        assertEquals("2 equipos", desktopDeviceCount(2))
        Locale.setDefault(Locale.JAPANESE)
        assertEquals("Messages", WorkspaceTab.CHAT.title)
        assertEquals("2 files", flashFileCount(2))
    }
}
