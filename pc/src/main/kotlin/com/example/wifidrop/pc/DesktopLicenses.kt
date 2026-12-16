package com.example.wifidrop.pc

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

internal fun desktopLicenseNotices(): String =
    DesktopWorkspaceState::class.java.classLoader
        .getResourceAsStream("open_source_licenses/NOTICES.txt")
        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: desktopCopy("No se encontró el archivo de licencias de esta instalación. Consulta LICENSE y los avisos de terceros que acompañan la distribución.", "License file unavailable. See LICENSE and the third-party notices included with this distribution.")

@Composable
internal fun DesktopLicensesDialog(onDismiss: () -> Unit) {
    val notices = remember { desktopLicenseNotices() }
    DesktopActionDialog(
        onDismissRequest = onDismiss, maxWidth = 720.dp,
        title = desktopCopy("Licencias de código abierto", "Open-source licenses"),
        text = { SelectionContainer { Text(notices, style = MaterialTheme.typography.body2, color = qetaraInk) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(desktopCopy("Cerrar", "Close")) } }
    )
}
