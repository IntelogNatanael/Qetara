package com.example.wifidrop

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadCopyStateTest : LocalizedResourcesTest() {
    @Test fun pendingPickerRestoresItsSourceNameWithoutStartingACopy() {
        val state = restoreDownloadCopyState(File("received", "document.pdf").path, interrupted = false)
        assertEquals(DownloadCopyPhase.CHOOSING, state.phase)
        assertEquals("document.pdf", state.fileName)
        assertNull(state.result)
    }

    @Test fun restoredInProgressCopyRequiresANewUserActionAndReportsUncertainty() {
        val state = restoreDownloadCopyState(null, interrupted = true)
        assertEquals(DownloadCopyPhase.IDLE, state.phase)
        assertEquals(DownloadCopyResult.INTERRUPTED, state.result)
    }

    @Test fun everyOutcomeHasLocalizedFeedbackIncludingIncompleteCleanup() {
        for (result in DownloadCopyResult.entries) {
            useAppLocale("es")
            val spanish = downloadCopyResultText(result)
            useAppLocale("en")
            val english = downloadCopyResultText(result)
            assertFalse(spanish.isBlank())
            assertFalse(english.isBlank())
            assertFalse(spanish == english)
        }
    }
}
