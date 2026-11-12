package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalContext
import com.sonson.zettaiexplorer.data.files.FileFacts
import com.sonson.zettaiexplorer.ui.theme.styledRow
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName

/**
 * A name clash during a paste, asked once per clash before anything starts. The two files are shown side by side (size and date, the newer
 * one marked) so the choice is informed, then three choices that each say what they do; none is red, because Replace sends the old file to
 * the trash and loses nothing. "Apply to the others" is offered only when others are waiting. Dismissing counts as "Skip" so the operation
 * never stays blocked.
 */
@Composable
fun ConflictDialog(prompt: ConflictPrompt, onDecision: (ConflictDecision) -> Unit) {
    var applyToAll by remember { mutableStateOf(false) }
    fun decide(choice: ConflictChoice) = onDecision(ConflictDecision(choice, applyToAll && prompt.others > 0))
    val existingIsNewer = (prompt.existing?.modifiedMillis ?: 0L) > (prompt.incoming?.modifiedMillis ?: 0L)
    val incomingIsNewer = (prompt.incoming?.modifiedMillis ?: 0L) > (prompt.existing?.modifiedMillis ?: 0L)
    AlertDialog(
        onDismissRequest = { decide(ConflictChoice.Skip) },
        title = { Text(stringResource(R.string.conflict_title, prompt.name)) },
        text = {
            Column {
                FactsRow(R.string.conflict_existing, prompt.existing, newer = existingIsNewer)
                FactsRow(R.string.conflict_new, prompt.incoming, newer = incomingIsNewer)
                Spacer(Modifier.height(12.dp))
                ChoiceRow(R.string.conflict_keep_both, R.string.conflict_keep_both_hint) { decide(ConflictChoice.KeepBoth) }
                ChoiceRow(R.string.conflict_skip, R.string.conflict_skip_hint) { decide(ConflictChoice.Skip) }
                ChoiceRow(R.string.conflict_replace, R.string.conflict_replace_hint) { decide(ConflictChoice.Replace) }
                if (prompt.others > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = BarButtonHeight).clickable(role = Role.Checkbox) { applyToAll = !applyToAll },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = applyToAll, onCheckedChange = null)
                        Text(
                            pluralStringResource(R.plurals.conflict_apply_others, prompt.others, prompt.others),
                            modifier = Modifier.padding(start = 12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {},
    )
}

/** One of the two files of a clash: its label, its size and date, and a mark on the newer one. */
@Composable
private fun FactsRow(label: Int, facts: FileFacts?, newer: Boolean) {
    val context = LocalContext.current
    val date = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(80.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (newer) Text(stringResource(R.string.conflict_newer), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        val text = when {
            facts == null -> "\u2014"
            facts.isDirectory -> stringResource(R.string.conflict_folder) + " \u00b7 " + date.format(java.util.Date(facts.modifiedMillis))
            else -> android.text.format.Formatter.formatFileSize(context, facts.sizeBytes) + " \u00b7 " + date.format(java.util.Date(facts.modifiedMillis))
        }
        // A dialog's text is the muted colour by default; the facts and the choices are what the user reads and presses, so the ink.
        Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** A choice of the clash question: what it is called and what it does, on the explorer's own row look. */
@Composable
private fun ChoiceRow(title: Int, hint: Int, onClick: () -> Unit) {
    Column(Modifier.styledRow(selected = false).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The question before items go to the trash. It says what will happen (the items go to the trash, they are not erased), how many and,
 * when the selection holds files only, how much room they take ([sizeBytes]); a folder's size is not known without a walk, so with one
 * in the selection no size is given.
 */
@Composable
fun DeleteDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit, sizeBytes: Long? = null) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.delete_confirm_title, count, count)) },
        text = {
            val body = if (sizeBytes != null) stringResource(R.string.delete_confirm_body_size, android.text.format.Formatter.formatFileSize(context, sizeBytes)) else stringResource(R.string.delete_confirm_body)
            Text(body, color = MaterialTheme.colorScheme.onSurface)
        },
        confirmButton = {
            DangerButton(onClick = onConfirm) { Text(stringResource(R.string.action_move_to_trash)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Rename one file. The base name (without the extension) is pre-selected so typing keeps the extension.
 * [prompt].problem is shown under the field; the confirm button stays off until the name passes the pure checks.
 */
@Composable
fun RenameDialog(
    prompt: RenamePrompt,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The field keeps its own selection state; the typed text is mirrored to the ViewModel.
    var field by remember {
        val dot = prompt.originalName.lastIndexOf('.')
        val end = if (dot > 0) dot else prompt.originalName.length
        mutableStateOf(TextFieldValue(prompt.originalName, TextRange(0, end)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val canConfirm = checkName(prompt.name.trim(), prompt.originalName) == null && prompt.problem == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    field = it
                    onTextChange(it.text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                isError = prompt.problem != null,
                supportingText = prompt.problem?.let { { Text(stringResource(it.message())) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm() }),
            )
        },
        confirmButton = {
            PrimaryButton(onClick = onConfirm, enabled = canConfirm) { Text(stringResource(R.string.action_rename)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Name a new folder (or, with [NewFolderPrompt.file], an empty file) in the folder being browsed. The confirm button stays off until the name passes the pure checks. */
@Composable
fun NewFolderDialog(
    prompt: NewFolderPrompt,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var field by remember { mutableStateOf(TextFieldValue("")) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val canConfirm = prompt.name.isNotBlank() && prompt.problem == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (prompt.file) R.string.new_file_title else R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    field = it
                    onTextChange(it.text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(if (prompt.file) R.string.new_file_hint else R.string.new_folder_hint)) },
                isError = prompt.problem != null && prompt.name.isNotBlank(),
                supportingText = prompt.problem?.takeIf { prompt.name.isNotBlank() }?.let { { Text(stringResource(it.message())) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canConfirm) onConfirm() }),
            )
        },
        confirmButton = {
            PrimaryButton(onClick = onConfirm, enabled = canConfirm) { Text(stringResource(R.string.new_folder_create)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Type a path to open: relative to the volume being browsed, or absolute ("/sdcard/DCIM", the path of a card). */
@Composable
fun GoToPathDialog(
    prompt: GoToPrompt,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var field by remember { mutableStateOf(TextFieldValue("")) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val canConfirm = prompt.text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.goto_title)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    field = it
                    onTextChange(it.text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(R.string.goto_hint)) },
                isError = prompt.problem != null,
                supportingText = prompt.problem?.let { { Text(stringResource(it.message())) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (canConfirm) onConfirm() }),
            )
        },
        confirmButton = {
            PrimaryButton(onClick = onConfirm, enabled = canConfirm) { Text(stringResource(R.string.goto_open)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun GoToProblem.message(): Int = when (this) {
    GoToProblem.Invalid -> R.string.excluded_err_invalid
    GoToProblem.Outside -> R.string.excluded_err_outside
    GoToProblem.NotAFolder -> R.string.excluded_err_missing
}

internal fun NameProblem.message(): Int = when (this) {
    NameProblem.Empty -> R.string.rename_error_empty
    NameProblem.Unchanged -> R.string.rename_error_empty
    NameProblem.InvalidChars -> R.string.rename_error_chars
    NameProblem.ReservedDots -> R.string.rename_error_dots
    NameProblem.TooLong -> R.string.rename_error_long
    NameProblem.Taken -> R.string.rename_error_taken
}
