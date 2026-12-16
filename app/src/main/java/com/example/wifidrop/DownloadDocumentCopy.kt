package com.example.wifidrop

import java.io.Closeable
import java.io.File
import java.io.OutputStream
import java.util.concurrent.CancellationException

internal enum class DownloadCopyResult {
    SAVED, CANCELED, FAILED, SOURCE_UNAVAILABLE, DESTINATION_OCCUPIED, DESTINATION_UNVERIFIED,
    CANCELED_PARTIAL, FAILED_PARTIAL, INTERRUPTED, PICKER_UNAVAILABLE
}

/** Only a newly created ACTION_CREATE_DOCUMENT result may implement this destination. */
internal interface DownloadCopyDestination {
    fun size(): Long?
    fun openOutput(): OutputStream
    fun deleteIncomplete(): Boolean
}

/** Closing provider streams happens on an IO thread, including when the user cancels a blocked write. */
internal class DownloadCopyControl {
    private val lock = Any()
    private var canceled = false
    private val resources = mutableListOf<Closeable>()

    fun requestCancel() { synchronized(lock) { canceled = true } }

    fun checkActive() {
        if (synchronized(lock) { canceled }) throw CancellationException("Copy canceled")
    }

    fun <T : Closeable> track(resource: T): T {
        val accepted = synchronized(lock) {
            if (canceled) false else { resources += resource; true }
        }
        if (!accepted) {
            runCatching { resource.close() }
            throw CancellationException("Copy canceled")
        }
        return resource
    }

    fun closeResources() {
        val closing = synchronized(lock) { resources.toList().also { resources.clear() } }
        closing.asReversed().forEach { runCatching { it.close() } }
    }
}

/** Never deletes or writes the received original; failed destinations are removed when possible. */
internal fun copyReceivedDownload(
    source: File,
    sourceDirectory: File,
    destination: DownloadCopyDestination,
    control: DownloadCopyControl
): DownloadCopyResult {
    var ownsEmptyDestination = false
    var failure = DownloadCopyResult.FAILED
    try {
        // Defensive guard for a provider returning an existing document despite CREATE_DOCUMENT.
        val size = destination.size()
        if (size == null || size < 0L) return DownloadCopyResult.DESTINATION_UNVERIFIED
        if (size > 0L) return DownloadCopyResult.DESTINATION_OCCUPIED
        ownsEmptyDestination = true
        control.checkActive()
        if (!source.isFile || source.canonicalFile.parentFile != sourceDirectory.canonicalFile) {
            failure = DownloadCopyResult.SOURCE_UNAVAILABLE
            error("Received source unavailable")
        }
        val expectedBytes = source.length()
        val expectedModified = source.lastModified()
        var written = 0L
        control.track(source.inputStream()).use { input ->
            control.track(destination.openOutput()).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    control.checkActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue
                    check(written <= expectedBytes - count) { "Received source changed" }
                    output.write(buffer, 0, count)
                    written += count
                }
                control.checkActive()
                check(written == expectedBytes && source.length() == expectedBytes &&
                    source.lastModified() == expectedModified) { "Received source changed" }
                output.flush()
            }
        }
        control.checkActive()
        return DownloadCopyResult.SAVED
    } catch (error: Exception) {
        failure = if (error is CancellationException || runCatching { control.checkActive() }.isFailure)
            DownloadCopyResult.CANCELED else failure
        // Close before deleting; some document providers refuse to delete an open document.
        control.closeResources()
        val removed = ownsEmptyDestination && runCatching { destination.deleteIncomplete() }.getOrDefault(false)
        if (!removed) {
            // A failed metadata lookup is not permission to delete an unknown document either.
            return if (failure == DownloadCopyResult.CANCELED) DownloadCopyResult.CANCELED_PARTIAL
                else DownloadCopyResult.FAILED_PARTIAL
        }
        return failure
    } finally {
        control.closeResources()
    }
}
