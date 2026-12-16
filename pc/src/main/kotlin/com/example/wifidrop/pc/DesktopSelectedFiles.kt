package com.example.wifidrop.pc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File

/** A compact summary always provides access to every selected file and its full path. */
@Composable
internal fun DesktopSelectedFiles(files: List<File>, enabled: Boolean, onClear: () -> Unit, onRemove: ((File) -> Unit)? = null, inspection: DesktopFilesInspection? = null) {
    if (files.isEmpty()) return
    val currentInspection = inspection ?: rememberDesktopFilesInspection(files, refreshEnabled = enabled)
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) DesktopSelectedFilesDialog(files, enabled = enabled, onRemove = onRemove, inspection = currentInspection) { reviewing = false }
    Surface(color = qetaraCanvas, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, qetaraLine)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            files.take(3).forEachIndexed { index, file ->
                if (index > 0) Divider(color = qetaraLine)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WorkspaceIcon(WorkspaceGlyph.FILE, color = qetaraTeal)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(file.name, style = MaterialTheme.typography.body2, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        DesktopSelectedFileDetail(currentInspection.detailFor(file))
                    }
                    onRemove?.let { remove -> DesktopRemoveFileButton(file, index, files.size, enabled) { remove(file) } }
                }
            }
            if (files.size > 3) Text(desktopCopy("+${files.size - 3} más", "+${files.size - 3} more"), Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.caption, color = qetaraMuted)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ reviewing = true }, modifier = Modifier.weight(1f).heightIn(min = 44.dp), contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(if (files.size == 1) desktopCopy("Revisar archivo", "Review file") else desktopCopy("Revisar ${files.size} archivos", "Review ${files.size} files"), modifier = Modifier.fillMaxWidth())
        }
        TextButton(onClear, enabled = enabled, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Quitar todos", "Remove all")) }
    }
}

@Composable
internal fun DesktopSelectedFilesDialog(files: List<File>, enabled: Boolean = true, onRemove: ((File) -> Unit)? = null, inspection: DesktopFilesInspection? = null, onDismiss: () -> Unit) {
    val currentInspection = inspection ?: rememberDesktopFilesInspection(files, refreshEnabled = enabled)
    val scroll = rememberLazyListState()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 720.dp),
        shape = RoundedCornerShape(16.dp), backgroundColor = qetaraCanvasElevated, contentColor = qetaraInk,
        title = { Text(if (files.size == 1) desktopCopy("Archivo seleccionado", "Selected file") else desktopCopy("${files.size} archivos seleccionados", "${files.size} selected files"), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(desktopCopy("Revisa los nombres completos y sus carpetas antes de enviar. Quitar un archivo de esta lista conserva el original.", "Check the full names and folders before sending. Removing a file from this list keeps the original."), style = MaterialTheme.typography.body2, color = qetaraMuted)
                Box(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    LazyColumn(state = scroll, modifier = Modifier.fillMaxWidth().padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(files, key = { _, file -> file.absolutePath }) { index, file ->
                            if (index > 0) Divider(Modifier.padding(bottom = 12.dp), color = qetaraLine)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                SelectionContainer(Modifier.weight(1f)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(file.name, style = MaterialTheme.typography.body2, fontWeight = FontWeight.SemiBold)
                                        Text(file.absolutePath, style = MaterialTheme.typography.caption, color = qetaraMuted)
                                        DesktopSelectedFileDetail(currentInspection.detailFor(file))
                                    }
                                }
                                onRemove?.let { remove -> DesktopRemoveFileButton(file, index, files.size, enabled) { remove(file) } }
                            }
                        }
                    }
                    VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                }
            }
        },
        confirmButton = { TextButton(onDismiss, modifier = Modifier.heightIn(min = 44.dp)) { Text(desktopCopy("Cerrar", "Close")) } }
    )
}

@Composable
private fun DesktopSelectedFileDetail(info: DesktopSelectedFileInfo?) {
    Text(
        info?.problem?.description ?: info?.bytes?.let(::formatBytes) ?: desktopCopy("Comprobando…", "Checking…"),
        style = MaterialTheme.typography.caption,
        color = if (info?.problem != null) MaterialTheme.colors.error else qetaraMuted
    )
}

@Composable
private fun DesktopRemoveFileButton(file: File, index: Int, count: Int, enabled: Boolean, onRemove: () -> Unit) {
    IconButton(onRemove, enabled = enabled, modifier = Modifier.size(44.dp).semantics {
        contentDescription = desktopCopy("Quitar ${file.name} de la selección, archivo ${index + 1} de $count", "Remove ${file.name} from selection, file ${index + 1} of $count")
    }) {
        WorkspaceIcon(WorkspaceGlyph.CLOSE, Modifier.size(18.dp), if (enabled) qetaraMuted else qetaraMuted.copy(alpha = 0.38f))
    }
}
