package com.example.wifidrop.pc

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal enum class DesktopSelectedFileProblem(private val label: DesktopText) {
    MISSING(DesktopText("Ya no está disponible", "No longer available")),
    NOT_FILE(DesktopText("No es un archivo", "Not a file")),
    UNREADABLE(DesktopText("No se puede leer", "Unreadable"));

    val description get() = label.resolve()
}

internal data class DesktopSelectedFileInfo(
    val file: File,
    val bytes: Long? = null,
    val problem: DesktopSelectedFileProblem? = null
)

/** Shared by send validation and the visible rows, so neither stats files during recomposition. */
internal data class DesktopFilesInspection(
    val files: List<File>,
    val details: List<DesktopSelectedFileInfo>? = null
) {
    private val byFile: Map<File, DesktopSelectedFileInfo> = details.orEmpty().associateBy { it.file.absoluteFile.normalize() }
    fun detailFor(file: File): DesktopSelectedFileInfo? = byFile[file.absoluteFile.normalize()]
    val sendIssue: String? get() = when {
        files.isEmpty() -> desktopCopy("Selecciona al menos un archivo.", "Select at least one file.")
        details == null -> desktopCopy("Comprobando los archivos seleccionados…", "Checking selected files…")
        else -> details.firstOrNull { it.problem != null }?.let { info ->
            desktopCopy("${info.file.name}: ${info.problem!!.description.lowercase()}. Revisa el archivo o quítalo de la selección.", "${info.file.name} · ${info.problem!!.description}. Check the file or remove it from your selection.")
        }
    }
}

internal fun inspectDesktopSelectedFile(file: File): DesktopSelectedFileInfo = try {
    when {
        !file.exists() -> DesktopSelectedFileInfo(file, problem = DesktopSelectedFileProblem.MISSING)
        !file.isFile -> DesktopSelectedFileInfo(file, problem = DesktopSelectedFileProblem.NOT_FILE)
        !file.canRead() -> DesktopSelectedFileInfo(file, problem = DesktopSelectedFileProblem.UNREADABLE)
        else -> DesktopSelectedFileInfo(file, bytes = file.length())
    }
} catch (_: SecurityException) {
    DesktopSelectedFileInfo(file, problem = DesktopSelectedFileProblem.UNREADABLE)
}

@Composable
internal fun rememberDesktopFilesInspection(files: List<File>, refreshEnabled: Boolean = true): DesktopFilesInspection {
    var inspection by remember(files) { mutableStateOf(DesktopFilesInspection(files)) }
    LaunchedEffect(files, refreshEnabled) {
        if (files.isEmpty() || (!refreshEnabled && inspection.details != null)) return@LaunchedEffect
        while (true) {
            inspection = withContext(Dispatchers.IO) {
                DesktopFilesInspection(files, files.map { file ->
                    ensureActive()
                    inspectDesktopSelectedFile(file)
                })
            }
            if (!refreshEnabled) break
            delay(2_000)
        }
    }
    return inspection
}
