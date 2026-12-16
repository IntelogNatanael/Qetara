package com.example.wifidrop

import com.example.wifidrop.protocol.flash.FlashText as FlashTextAttachment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Initialized once per app process, on IO. A service restart keeps prepared attachments.
 * On a cold start the in-memory selection is empty, so older staged copies have no owner.
 */
internal class FlashStagingStore(noBackupDir: File, legacyCache: File) {
    private val root = File(noBackupDir, "flash-staging")
    val texts = File(root, "flash-text-outgoing")

    init {
        for (base in listOf(root, legacyCache)) {
            // A storage failure while cleaning an old process must not prevent app startup.
            runCatching { cleanAbandoned(base) }
        }
    }

    fun newImportDirectory(): File =
        File(root, "flash-outgoing/${UUID.randomUUID()}").apply { check(mkdirs()) }

    fun discard(file: File): Boolean = deletePreparedFlashFile(file, root)

    private fun cleanAbandoned(base: File) {
        // Restrict cleanup to the two staging layouts. Do not walk arbitrary subdirectories.
        val imports = File(base, "flash-outgoing")
        imports.listFiles()?.forEach { folder ->
            if (!isImport(folder) || !folder.isDirectory) return@forEach
            folder.listFiles()?.forEach { file -> deletePreparedFlashFile(file, base) }
            folder.delete()
        }
        val messages = File(base, "flash-text-outgoing")
        messages.listFiles()?.forEach { file ->
            if (file.isFile && FlashTextAttachment.isTextFileName(file.name)) file.delete()
        }
    }

    private fun isImport(file: File) = runCatching {
        UUID.fromString(file.name).toString() == file.name && file.canonicalFile.parentFile == file.parentFile?.canonicalFile
    }.getOrDefault(false)
}

internal suspend fun prepareFlashImportFile(
    staged: MutableList<File>,
    prepare: CoroutineScope.() -> File
) {
    withContext(Dispatchers.IO) {
        // Register cleanup ownership before dispatching back: cancellation can discard the result
        // of withContext even after the provider has finished writing the entire file.
        staged += prepare()
    }
}

/** Never remove a provider original or anything outside one private outgoing import directory. */
internal fun deletePreparedFlashFile(file: File, stagingDir: File): Boolean = runCatching {
    val root = File(stagingDir, "flash-outgoing").canonicalFile
    val prepared = file.canonicalFile
    val directory = prepared.parentFile ?: return@runCatching false
    if (directory.parentFile != root || !prepared.isFile) return@runCatching false
    prepared.delete().also { deleted -> if (deleted) directory.delete() }
}.getOrDefault(false)
