package com.example.wifidrop

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import java.io.Closeable
import java.io.File
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class DownloadCopyPhase { IDLE, CHOOSING, SAVING, CANCELING }

internal data class DownloadCopyState(
    val phase: DownloadCopyPhase = DownloadCopyPhase.IDLE,
    val fileName: String = "",
    val result: DownloadCopyResult? = null,
    val resultId: Long = 0L
)

internal fun restoreDownloadCopyState(pendingPath: String?, interrupted: Boolean): DownloadCopyState =
    DownloadCopyState(
        phase = if (!interrupted && pendingPath != null) DownloadCopyPhase.CHOOSING else DownloadCopyPhase.IDLE,
        fileName = pendingPath?.let { File(it).name }.orEmpty(),
        result = if (interrupted) DownloadCopyResult.INTERRUPTED else null,
        resultId = if (interrupted) 1L else 0L
    )

/** Retained for the Activity: leaving Downloads or rotating must not interrupt a provider write. */
internal class DownloadCopyViewModel(
    context: Context,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var control: DownloadCopyControl? = null
    private val pendingPath = savedState.get<String>(PENDING_SOURCE)
    private val interrupted = savedState.get<String>(ACTIVE_DESTINATION) != null
    private val mutableState = MutableStateFlow(restoreDownloadCopyState(pendingPath, interrupted))
    val state = mutableState.asStateFlow()

    init {
        if (interrupted) {
            // A restored snapshot can predate a successful write. Never delete or overwrite its
            // destination: it may already be the user's complete copy. Report the uncertainty.
            savedState[ACTIVE_DESTINATION] = null
            savedState[PENDING_SOURCE] = null
        }
    }

    fun prepare(file: File): Boolean {
        if (mutableState.value.phase != DownloadCopyPhase.IDLE) return false
        savedState[PENDING_SOURCE] = file.absolutePath
        mutableState.value = mutableState.value.copy(
            phase = DownloadCopyPhase.CHOOSING, fileName = file.name, result = null
        )
        return true
    }

    fun pickerUnavailable() {
        savedState[PENDING_SOURCE] = null
        complete(DownloadCopyResult.PICKER_UNAVAILABLE)
    }

    fun documentChosen(uri: Uri?) {
        val path = savedState.get<String>(PENDING_SOURCE) ?: return
        savedState[PENDING_SOURCE] = null
        if (uri == null) {
            complete(DownloadCopyResult.CANCELED)
            return
        }
        // Do not accept a route back to the app's original FileProvider file.
        if (uri.scheme != "content" || uri.authority == "${appContext.packageName}.fileprovider") {
            complete(DownloadCopyResult.FAILED)
            return
        }
        val copyControl = DownloadCopyControl()
        control = copyControl
        savedState[ACTIVE_DESTINATION] = uri.toString()
        mutableState.value = mutableState.value.copy(phase = DownloadCopyPhase.SAVING, result = null)
        scope.launch {
            // The explicit control closes blocked provider streams. Even Activity finish before
            // IO starts must run cancellation cleanup for the document just created by the picker.
            val result = withContext(NonCancellable + Dispatchers.IO) {
                copyReceivedDownload(
                    source = File(path),
                    sourceDirectory = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "WifiDropReceived"),
                    destination = AndroidCreatedDownloadDocument(appContext, uri, copyControl),
                    control = copyControl
                )
            }
            if (isActive) {
                control = null
                savedState[ACTIVE_DESTINATION] = null
                complete(result)
            }
        }
    }

    fun cancelCopy() {
        val active = control ?: return
        active.requestCancel()
        mutableState.value = mutableState.value.copy(phase = DownloadCopyPhase.CANCELING)
        scope.launch(NonCancellable + Dispatchers.IO) { active.closeResources() }
    }

    fun acknowledge(resultId: Long) {
        if (mutableState.value.resultId == resultId) mutableState.value = mutableState.value.copy(result = null)
    }

    private fun complete(result: DownloadCopyResult) {
        mutableState.value = mutableState.value.copy(
            phase = DownloadCopyPhase.IDLE, result = result, resultId = mutableState.value.resultId + 1
        )
    }

    override fun onCleared() {
        control?.let { active ->
            active.requestCancel()
            scope.launch(NonCancellable + Dispatchers.IO) { active.closeResources() }
        }
        scope.cancel()
        super.onCleared()
    }

    private companion object {
        const val PENDING_SOURCE = "qetara.downloadCopy.source"
        const val ACTIVE_DESTINATION = "qetara.downloadCopy.destination"
    }
}

internal class AndroidCreatedDownloadDocument(
    context: Context,
    private val uri: Uri,
    private val control: DownloadCopyControl
) : DownloadCopyDestination {
    private val resolver = context.applicationContext.contentResolver
    private val signal = CancellationSignal()

    override fun size(): Long? {
        control.track(Closeable { signal.cancel() })
        return resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null, signal)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.getLong(index) else null
        }
    }

    override fun openOutput(): OutputStream {
        control.checkActive()
        val descriptor = resolver.openFileDescriptor(uri, "w", signal)
            ?: error("Document output unavailable")
        return ParcelFileDescriptor.AutoCloseOutputStream(descriptor)
    }

    override fun deleteIncomplete(): Boolean = DocumentsContract.deleteDocument(resolver, uri)
}

@Composable
private fun rememberDownloadCopyViewModel(): DownloadCopyViewModel {
    val context = LocalContext.current
    val owner = context.findActivity() as? ComponentActivity
        ?: error("Qetara requires an Activity that owns saved state")
    return remember(owner) {
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                require(modelClass == DownloadCopyViewModel::class.java)
                val savedExtras = MutableCreationExtras(extras).apply { this[DEFAULT_ARGS_KEY] = Bundle.EMPTY }
                return DownloadCopyViewModel(context.applicationContext, savedExtras.createSavedStateHandle()) as T
            }
        }
        ViewModelProvider(owner.viewModelStore, factory, owner.defaultViewModelCreationExtras)[DownloadCopyViewModel::class.java]
    }
}

internal class DownloadCopyActions(val state: DownloadCopyState, val save: (File) -> Unit) {
    val enabled: Boolean get() = state.phase == DownloadCopyPhase.IDLE
}

@Composable
internal fun rememberDownloadCopyActions(snackbar: SnackbarHostState): DownloadCopyActions {
    val copyViewModel = rememberDownloadCopyViewModel()
    val copyState by copyViewModel.state.collectAsState()
    val saveCopyLauncher = rememberLauncherForActivityResult(CreateReceivedDocument(), copyViewModel::documentChosen)
    LaunchedEffect(copyState.phase, copyState.resultId) {
        when (copyState.phase) {
            DownloadCopyPhase.SAVING -> {
                val result = snackbar.showSnackbar(
                    message = appString(R.string.download_copy_saving, copyState.fileName),
                    actionLabel = appString(R.string.download_copy_cancel),
                    duration = SnackbarDuration.Indefinite
                )
                if (result == SnackbarResult.ActionPerformed) copyViewModel.cancelCopy()
            }
            DownloadCopyPhase.CANCELING -> snackbar.showSnackbar(
                appString(R.string.download_copy_canceling), duration = SnackbarDuration.Indefinite
            )
            DownloadCopyPhase.IDLE -> copyState.result?.let {
                snackbar.showSnackbar(downloadCopyResultText(it), withDismissAction = true)
                copyViewModel.acknowledge(copyState.resultId)
            }
            DownloadCopyPhase.CHOOSING -> Unit
        }
    }
    fun saveCopy(file: File) {
        if (copyViewModel.prepare(file)) {
            runCatching { saveCopyLauncher.launch(file.name) }.onFailure { copyViewModel.pickerUnavailable() }
        }
    }
    return DownloadCopyActions(copyState, ::saveCopy)
}

internal fun downloadCopyResultText(result: DownloadCopyResult): String = appString(when (result) {
    DownloadCopyResult.SAVED -> R.string.download_copy_saved
    DownloadCopyResult.CANCELED -> R.string.download_copy_canceled
    DownloadCopyResult.FAILED -> R.string.download_copy_failed
    DownloadCopyResult.SOURCE_UNAVAILABLE -> R.string.download_copy_source_unavailable
    DownloadCopyResult.DESTINATION_UNVERIFIED -> R.string.download_copy_unverified
    DownloadCopyResult.DESTINATION_OCCUPIED -> R.string.download_copy_destination_occupied
    DownloadCopyResult.CANCELED_PARTIAL, DownloadCopyResult.FAILED_PARTIAL -> R.string.download_copy_partial
    DownloadCopyResult.INTERRUPTED -> R.string.download_copy_interrupted
    DownloadCopyResult.PICKER_UNAVAILABLE -> R.string.download_copy_picker_unavailable
})
