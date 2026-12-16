package com.example.wifidrop.protocol

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

// Keep the Windows-only NIO types out of Android 24/25's rename path.
internal fun windowsReservation(target: File): () -> Boolean {
    // Windows can return a null fileKey. Compare the timestamps as well, and
    // never follow a replacement link when deciding whether to move or clean up.
    fun snapshot() = try {
        Files.readAttributes(
            target.toPath(), BasicFileAttributes::class.java,
            LinkOption.NOFOLLOW_LINKS
        ).takeIf { it.isRegularFile && it.size() == 0L }
    } catch (_: IOException) { null }
    val original = snapshot()
    return {
        val current = snapshot()
        original != null && current != null && current.fileKey() == original.fileKey() &&
            current.creationTime() == original.creationTime() && current.lastModifiedTime() == original.lastModifiedTime()
    }
}

/** Only retry a denied Windows rename, never the receipt callback or the transfer. */
internal fun moveOnWindows(
    stillOwned: () -> Boolean, pause: (Long) -> Unit = Thread::sleep, move: () -> Unit
) {
    var delayMs = 8L
    while (true) {
        if (!stillOwned()) throw IOException("destino reservado modificado")
        try {
            move()
            return
        } catch (denied: AccessDeniedException) {
            if (delayMs > 64L) throw denied
            try {
                pause(delayMs)
            } catch (stop: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("publicación interrumpida").apply { initCause(stop) }
            }
            delayMs *= 2
        }
    }
}
