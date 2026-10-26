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

/** The words of the picker for one use: its title, the mark on a folder already chosen, and the action under the list. */
data class PickerTexts(val title: Int, val mark: Int, val add: Int, val remove: Int)

/** The settings page's use: choosing the folders to exclude from scans. */
val ExcludePickerTexts = PickerTexts(R.string.picker_title, R.string.picker_excluded_mark, R.string.picker_exclude, R.string.picker_include)

/** The settings page's other use: choosing the folders the audio player reads. */
val AudioPickerTexts = PickerTexts(R.string.audio_picker_title, R.string.audio_picker_mark, R.string.audio_picker_add, R.string.audio_picker_remove)

/**
 * A small folder browser to choose folders without typing a path: the mounted storages first, then the sub-folders of the
 * folder shown. A tap on a folder goes into it; the action under the list adds the folder being shown to what is chosen, or
 * removes it. Folders already chosen ([marked]) carry a mark. Nothing is chosen from the list of storages (a storage cannot be
 * chosen whole).
 */
@Composable
fun FolderPickerDialog(
    state: PickerState,
    marked: Set<String>,
    onOpen: (File) -> Unit,
    onUp: () -> Unit,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    texts: PickerTexts = ExcludePickerTexts,
) {
    val dir = state.dir
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(texts.title)) },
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
                        item(key = "up") { PickerRow(stringResource(R.string.picker_up), markText = null, onClick = onUp) }
                    }
                    items(state.folders, key = { it.path }) { folder ->
                        val label = if (dir == null) {
                            state.volumes.firstOrNull { it.path == folder.path }?.label ?: stringResource(R.string.storage_root)
                        } else {
                            folder.name
                        }
                        PickerRow(label, markText = if (folder.path in marked) stringResource(texts.mark) else null, onClick = { onOpen(folder) })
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
                    Text(stringResource(if (dir.path in marked) texts.remove else texts.add))
                }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.picker_close)) } },
    )
}

@Composable
private fun PickerRow(label: String, markText: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (markText != null) {
            Text(
                markText,
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
