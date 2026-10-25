package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import java.io.File

/**
 * A small folder browser to choose what to exclude without typing a path: the mounted storages first, then the sub-folders of the
 * folder shown. A tap on a folder goes into it; the action under the list excludes the folder being shown, or stops excluding it.
 * Folders already excluded are marked. Nothing is excluded from the list of storages (a storage cannot be excluded whole).
 */
@Composable
fun FolderPickerDialog(
    state: PickerState,
    excluded: Set<String>,
    onOpen: (File) -> Unit,
    onUp: () -> Unit,
    onToggle: () -> Unit,
    onClose: () -> Unit,
) {
    val dir = state.dir
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.picker_title)) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(
                    text = dir?.path ?: stringResource(R.string.picker_storages),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    if (dir != null) {
                        item(key = "up") { PickerRow(stringResource(R.string.picker_up), marked = false, onClick = onUp) }
                    }
                    items(state.folders, key = { it.path }) { folder ->
                        val label = if (dir == null) {
                            state.volumes.firstOrNull { it.path == folder.path }?.label ?: stringResource(R.string.storage_root)
                        } else {
                            folder.name
                        }
                        PickerRow(label, marked = folder.path in excluded, onClick = { onOpen(folder) })
                    }
                    if (dir != null && state.folders.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.picker_empty),
                                modifier = Modifier.padding(vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            if (dir != null) {
                TextButton(onClick = onToggle) {
                    Text(stringResource(if (dir.path in excluded) R.string.picker_include else R.string.picker_exclude))
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.picker_close)) } },
    )
}

@Composable
private fun PickerRow(label: String, marked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (marked) {
            Text(
                stringResource(R.string.picker_excluded_mark),
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
