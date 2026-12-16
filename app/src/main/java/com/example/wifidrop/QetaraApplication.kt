package com.example.wifidrop

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class QetaraApplication : Application() {
    private val fileJobs = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Lazy initialization also serializes cold-start cleanup with the first import.
    internal val flashStaging by lazy { FlashStagingStore(noBackupFilesDir, cacheDir) }

    override fun onCreate() {
        super.onCreate()
        AppStrings.initialize(this)
        fileJobs.launch { flashStaging }
    }

    // Deselecting a file can be immediately followed by stopping the service.
    internal fun discardFlashImports(files: List<File>) {
        if (files.isNotEmpty()) fileJobs.launch { files.forEach { flashStaging.discard(it) } }
    }
}
