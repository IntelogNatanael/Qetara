package com.example.wifidrop.pc

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Measure the title and actions first. Only the scrollable review uses the remaining height. */
@Composable
internal fun DesktopReviewDialog(
    title: String,
    onDismiss: () -> Unit,
    maxWidth: Dp = 600.dp,
    dismissOnClickOutside: Boolean = true,
    actions: @Composable (compact: Boolean) -> Unit,
    content: @Composable (compact: Boolean) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissOnClickOutside)
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = maxWidth)) {
            val largeText = LocalDensity.current.fontScale > 1.3f
            val compact = maxHeight < (if (largeText) 680.dp else 540.dp)
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = qetaraCanvasElevated, contentColor = qetaraInk) {
                Column(
                    Modifier.padding(horizontal = if (compact) 16.dp else 24.dp, vertical = if (compact) 10.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp)
                ) {
                    Text(title, Modifier.semantics { heading() },
                        style = if (largeText) MaterialTheme.typography.subtitle1 else MaterialTheme.typography.h6,
                        fontWeight = FontWeight.SemiBold)
                    Box(Modifier.fillMaxWidth().weight(1f, fill = false)) { content(compact) }
                    actions(compact)
                }
            }
        }
    }
}

/** Dialogs with a single scroll surface and actions that can wrap onto a second row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DesktopActionDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    maxWidth: Dp = 600.dp,
    text: @Composable () -> Unit
) {
    val scroll = key(title) { rememberScrollState() }
    DesktopReviewDialog(title, onDismissRequest, maxWidth,
        actions = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    ) {
        Box(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(end = 12.dp)) { text() }
            if (scroll.maxValue > 0) {
                VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
        }
    }
}
