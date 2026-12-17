package com.example.wifidrop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun PreparedFilesDialog(
    names: List<String>,
    onRemove: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    QetaraAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shell_prepared_files)) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(names) { index, name ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.prepared_remove_one, index + 1, name))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.shell_done)) } }
    )
}
