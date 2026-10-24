package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.Progress

private val BarButtonHeight = 48.dp

/** Bottom bar while files are selected: frequent actions on the left, the destructive one alone on the far right. */
@Composable
fun SelectionBar(onCut: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onCut, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cut))
            }
            TextButton(onClick = onCopy, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_copy))
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onDelete,
                modifier = Modifier.heightIn(min = BarButtonHeight),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.action_delete)) }
        }
    }
}

/** Bottom bar while the clipboard holds files and nothing is selected: paste into the folder being browsed. */
@Composable
fun PasteBar(
    mode: ClipboardMode,
    count: Int,
    canPaste: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(
                        if (mode == ClipboardMode.Cut) R.plurals.clipboard_move else R.plurals.clipboard_copy,
                        count,
                        count,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!canPaste) {
                    Text(
                        text = stringResource(R.string.paste_pick_other),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(onClick = onPaste, enabled = canPaste, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_paste_here))
            }
        }
    }
}

@Composable
fun ProgressBanner(progress: Progress) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.progress_working, progress.done.coerceAtMost(progress.total), progress.total) +
                if (progress.current.isNotEmpty()) " · ${progress.current}" else "",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        LinearProgressIndicator(
            progress = { if (progress.total == 0) 0f else progress.done.toFloat() / progress.total },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

/** A name clash during a paste. Dismissing counts as "Skip" so the operation never stays blocked. */
@Composable
fun ConflictDialog(name: String, onDecision: (ConflictDecision) -> Unit) {
    var applyToAll by remember { mutableStateOf(false) }
    fun decide(choice: ConflictChoice) = onDecision(ConflictDecision(choice, applyToAll))
    AlertDialog(
        onDismissRequest = { decide(ConflictChoice.Skip) },
        title = { Text(stringResource(R.string.conflict_title, name)) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = BarButtonHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = applyToAll, onCheckedChange = { applyToAll = it })
                Text(stringResource(R.string.conflict_apply_all))
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { decide(ConflictChoice.KeepBoth) }) {
                    Text(stringResource(R.string.conflict_keep_both))
                }
                TextButton(onClick = { decide(ConflictChoice.Skip) }) { Text(stringResource(R.string.conflict_skip)) }
                TextButton(
                    onClick = { decide(ConflictChoice.Replace) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.conflict_replace)) }
            }
        },
    )
}

@Composable
fun DeleteDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.delete_confirm_title, count, count)) },
        text = { Text(stringResource(R.string.delete_confirm_body)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
