package com.example.wifidrop

import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceivedFileHistoryTest {
    private val metadata = IncomingFileMetadata("Informe.pdf", 12_000L, "192.0.2.7", "Equipo QA")

    @Test fun interruptedReceiptKeepsTheRightSenderAndHasNoActionToOpenAPartial() {
        val entry = metadata.failedHistory(IOException("transferencia incompleta"))
        assertEquals(TransferDirection.RECEIVED, entry.direction)
        assertEquals(TransferOutcome.FAILED, entry.outcome)
        assertEquals(metadata.name, entry.fileName)
        assertEquals(metadata.bytes, entry.bytes)
        assertEquals(metadata.peerLabel, entry.peerLabel)
        assertEquals(metadata.peerIp, entry.peerIp)
        assertEquals("transferencia incompleta", entry.errorCause)
        assertNull(entry.route)
        assertEquals("file_error", metadata.failedHistory(IOException()).errorCause)
        assertEquals(listOf(entry), filterDownloadHistory(listOf(entry), "equipo", DownloadHistoryFilter.ATTENTION))
    }

    @Test fun canceledReceiveHasNeitherFailureDetailNorAnOpenAction() {
        val entry = metadata.failedHistory(CancellationException("canceled"))
        assertEquals(TransferOutcome.CANCELED, entry.outcome)
        assertNull(entry.route)
        assertNull(entry.errorCause)
    }

    @Test fun onlySuccessfulReceiptsWithALocalOriginalOfferTheExportShortcut() {
        val path = "/storage/WifiDropReceived/Informe.pdf"
        val failed = metadata.failedHistory(IOException())
        val saved = failed.copy(outcome = TransferOutcome.SUCCESS, route = path, errorCause = null)
        val examples = listOf(
            saved, saved.copy(route = "content://downloads/22"), saved.copy(route = "file:///Download/Informe.pdf"),
            saved.copy(direction = TransferDirection.SENT, route = "/storage/Source.pdf"),
            failed.copy(route = "/storage/partial")
        )
        assertEquals(setOf(path), examples.localReceiptPaths())
    }
}
