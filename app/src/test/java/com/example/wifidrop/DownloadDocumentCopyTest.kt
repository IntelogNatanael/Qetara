package com.example.wifidrop

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadDocumentCopyTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun copiesCompleteBytesIncludingEmptyFilesAndPreservesOriginal() {
        for (bytes in listOf(byteArrayOf(), ByteArray(200_000) { (it % 251).toByte() })) {
            val source = temporary.newFile().apply { writeBytes(bytes) }
            val destination = Destination()
            assertEquals(DownloadCopyResult.SAVED,
                copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
            assertArrayEquals(bytes, destination.bytes.toByteArray())
            assertArrayEquals(bytes, source.readBytes())
            assertFalse(destination.deleted)
        }
    }

    @Test fun missingOrNegativeLengthNeverMeansPermissionToOverwriteOrDelete() {
        val source = temporary.newFile("source.pdf").apply { writeText("original") }
        for (length in listOf(null, -1L)) {
            val destination = Destination(existingBytes = length)
            assertEquals(DownloadCopyResult.DESTINATION_UNVERIFIED,
                copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
            assertFalse(destination.opened)
            assertFalse(destination.deleted)
            assertEquals("original", source.readText())
        }
    }

    @Test fun neverOpensOrDeletesAnExistingNonemptyDocument() {
        val source = temporary.newFile().apply { writeText("original") }
        val destination = Destination(existingBytes = 10L)
        assertEquals(DownloadCopyResult.DESTINATION_OCCUPIED,
            copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
        assertFalse(destination.opened)
        assertFalse(destination.deleted)
        assertEquals("original", source.readText())
    }

    @Test fun failedWriteRemovesOnlyCreatedDestination() {
        val source = temporary.newFile().apply { writeText("original") }
        val destination = Destination(output = object : OutputStream() {
            override fun write(value: Int) { throw IOException("No space") }
        })
        assertEquals(DownloadCopyResult.FAILED,
            copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
        assertTrue(destination.deleted)
        assertEquals("original", source.readText())
    }

    @Test fun cleanupFailureIsReportedInsteadOfClaimingNoPartialCopyRemains() {
        val source = temporary.newFile().apply { writeText("original") }
        val destination = Destination(deleteSucceeds = false, output = object : OutputStream() {
            override fun write(value: Int) { throw IOException("Provider stopped") }
        })
        assertEquals(DownloadCopyResult.FAILED_PARTIAL,
            copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
        assertEquals("original", source.readText())
    }

    @Test fun canceledCopyClosesBlockedProviderAndRemovesPartialDocument() {
        val source = temporary.newFile().apply { writeBytes(ByteArray(200_000)) }
        val entered = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val destination = Destination(output = object : OutputStream() {
            override fun write(value: Int) {
                entered.countDown()
                check(closed.await(3, TimeUnit.SECONDS)) { "Cancellation did not close output" }
                throw IOException("Stream closed")
            }
            override fun close() { closed.countDown() }
        })
        val control = DownloadCopyControl()
        val executor = Executors.newSingleThreadExecutor()
        try {
            val pending = executor.submit<DownloadCopyResult> {
                copyReceivedDownload(source, temporary.root, destination, control)
            }
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            control.requestCancel()
            control.closeResources()
            assertEquals(DownloadCopyResult.CANCELED, pending.get(2, TimeUnit.SECONDS))
            assertTrue(destination.deleted)
            assertEquals(200_000L, source.length())
        } finally { executor.shutdownNow() }
    }

    @Test fun sourceOutsideReceivedDirectoryCannotBeCopiedOrDeleted() {
        val source = temporary.newFile().apply { writeText("outside") }
        val allowedDirectory = temporary.newFolder()
        val destination = Destination()
        assertEquals(DownloadCopyResult.SOURCE_UNAVAILABLE,
            copyReceivedDownload(source, allowedDirectory, destination, DownloadCopyControl()))
        assertFalse(destination.opened)
        assertTrue(destination.deleted)
        assertEquals("outside", source.readText())
    }

    @Test fun missingSourceRemovesCreatedEmptyDocument() {
        val destination = Destination()
        assertEquals(DownloadCopyResult.SOURCE_UNAVAILABLE,
            copyReceivedDownload(File(temporary.root, "missing.pdf"), temporary.root, destination, DownloadCopyControl()))
        assertFalse(destination.opened)
        assertTrue(destination.deleted)
    }

    @Test fun unavailableDestinationMetadataDoesNotPermitOverwritingOrDeleting() {
        val source = temporary.newFile().apply { writeText("original") }
        val destination = object : DownloadCopyDestination {
            override fun size(): Long? = throw IOException("Provider unavailable")
            override fun openOutput(): OutputStream = error("Must not write an unknown destination")
            override fun deleteIncomplete(): Boolean = error("Must not delete an unknown destination")
        }
        assertEquals(DownloadCopyResult.FAILED_PARTIAL,
            copyReceivedDownload(source, temporary.root, destination, DownloadCopyControl()))
        assertEquals("original", source.readText())
    }

    private class Destination(
        private val existingBytes: Long? = 0L,
        private val deleteSucceeds: Boolean = true,
        private val output: OutputStream? = null
    ) : DownloadCopyDestination {
        val bytes = ByteArrayOutputStream()
        var opened = false
        var deleted = false
        override fun size(): Long? = existingBytes
        override fun openOutput(): OutputStream { opened = true; return output ?: bytes }
        override fun deleteIncomplete(): Boolean { deleted = true; return deleteSucceeds }
    }
}
