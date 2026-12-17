package com.example.wifidrop

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Material dialogs have a separate Compose owner. Carry over Qetara's reading
 * scale while keeping the dialog window's own pixel density and Material defaults. */
@Composable
internal fun QetaraAlertDialog(
    onDismissRequest: () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor
) {
    val fontScale = LocalDensity.current.fontScale
    AlertDialog(
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = containerColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        icon = icon?.let { dialogContent(fontScale, it) },
        title = title?.let { dialogContent(fontScale, it) },
        text = dialogContent(fontScale, text),
        confirmButton = dialogContent(fontScale, confirmButton),
        dismissButton = dismissButton?.let { dialogContent(fontScale, it) }
    )
}

private fun dialogContent(fontScale: Float, content: @Composable () -> Unit): @Composable () -> Unit = {
    val window = LocalDensity.current
    val density = remember(window, fontScale) {
        if (window.fontScale == fontScale) window else Density(window.density, fontScale)
    }
    CompositionLocalProvider(LocalDensity provides density, content = content)
}
