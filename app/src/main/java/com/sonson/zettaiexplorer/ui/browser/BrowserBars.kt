package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.ui.theme.Glyphs
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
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
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName

private val BarButtonHeight = 48.dp

/**
 * Bottom bar while files are selected: frequent actions on the left (each an icon over its label, so they are told apart at a
 * glance), the destructive one alone on the far right. Rename and "Folder" need exactly one item (the latter only in a list of results); share needs files only (no folder).
 */
@Composable
fun SelectionBar(
    canRename: Boolean,
    canShare: Boolean,
    starred: Boolean,
    onFavourite: () -> Unit,
    onTags: () -> Unit,
    onCut: () -> Unit,
    onCopy: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    /** Cut, Copy and Rename belong to a folder being browsed; a list that cannot paste (the Gallery) leaves them out. */
    clipboardActions: Boolean = true,
    /** In a list of results: opens the folder of the one item selected. Null where the list is a folder (there is nowhere to go). */
    onShowFolder: (() -> Unit)? = null,
    canShowFolder: Boolean = false,
    /** Zips the selection into the folder being browsed; null where there is no such folder (a list of results, the Gallery). */
    onZip: (() -> Unit)? = null,
    /** Opens the properties of the one item selected; null where there is no such dialog (the Gallery). */
    onProperties: (() -> Unit)? = null,
    canProperties: Boolean = false,
    /** Puts the full path of every selected item on the clipboard; null where paths mean nothing to show (the Gallery). */
    onCopyPath: (() -> Unit)? = null,
    /** Move or copy the selection to a folder chosen from a picker; null where Cut and Copy are in the bar (the explorer). */
    onMoveTo: (() -> Unit)? = null,
    onCopyTo: (() -> Unit)? = null,
) {
    val grey = MaterialTheme.colorScheme.onSurface
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The frequent actions scroll when the screen is narrow or the font large; Delete stays put, whole, on the right.
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                if (clipboardActions) {
                    BarAction(Glyphs.Cut, R.string.action_cut, grey, onClick = onCut)
                    BarAction(Glyphs.Copy, R.string.action_copy, grey, onClick = onCopy)
                    BarAction(Glyphs.Pencil, R.string.action_rename, grey, enabled = canRename, onClick = onRename)
                }
                if (onShowFolder != null) BarAction(Glyphs.Folder, R.string.action_show_folder, grey, enabled = canShowFolder, onClick = onShowFolder)
                BarAction(Glyphs.Share, R.string.action_share, grey, enabled = canShare, onClick = onShare)
                BarAction(
                    icon = if (starred) Icons.Default.Star else Glyphs.StarOutline,
                    label = R.string.action_favourite,
                    tint = if (starred) MaterialTheme.colorScheme.primary else grey,
                    onClick = onFavourite,
                )
                MoreActions(
                    tint = grey,
                    onZip = if (clipboardActions) onZip else null,
                    onTags = onTags,
                    onProperties = onProperties,
                    canProperties = canProperties,
                    onCopyPath = onCopyPath,
                    onMoveTo = onMoveTo,
                    onCopyTo = onCopyTo,
                )
            }
            BarAction(Glyphs.Trash, R.string.action_delete, MaterialTheme.colorScheme.error, onClick = onDelete)
        }
    }
}

/**
 * The actions used less often, behind one "More" button so the bar always fits a phone and nothing hides past its edge: Zip (where a
 * folder is being browsed), Tags and Properties (one item at a time).
 */
@Composable
private fun MoreActions(
    tint: Color,
    onZip: (() -> Unit)?,
    onTags: () -> Unit,
    onProperties: (() -> Unit)?,
    canProperties: Boolean,
    onCopyPath: (() -> Unit)?,
    onMoveTo: (() -> Unit)?,
    onCopyTo: (() -> Unit)?,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        BarAction(Icons.Default.MoreVert, R.string.action_more, tint, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (onMoveTo != null) MoreItem(Glyphs.Cut, R.string.action_move_to) { open = false; onMoveTo() }
            if (onCopyTo != null) MoreItem(Glyphs.Copy, R.string.action_copy_to) { open = false; onCopyTo() }
            if (onZip != null) MoreItem(Glyphs.Archive, R.string.action_zip) { open = false; onZip() }
            MoreItem(Glyphs.Tag, R.string.action_tags) { open = false; onTags() }
            if (onCopyPath != null) MoreItem(Glyphs.Copy, R.string.action_copy_path) { open = false; onCopyPath() }
            if (onProperties != null) MoreItem(Glyphs.Info, R.string.action_properties, enabled = canProperties) { open = false; onProperties() }
        }
    }
}

@Composable
private fun MoreItem(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) },
        enabled = enabled,
        onClick = onClick,
    )
}

/** One action of the bar: an icon over a short label, at least 56 by 56 dp. A disabled one is dimmed. */
@Composable
internal fun BarAction(icon: ImageVector, label: Int, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    Column(
        modifier = Modifier
            .widthIn(min = 56.dp)
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** Bottom bar while the clipboard holds files and nothing is selected: paste into the folder being browsed. */
@Composable
fun PasteBar(
    mode: ClipboardMode,
    count: Int,
    canPaste: Boolean,
    busy: Boolean,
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
                if (!canPaste && !busy) {
                    Text(
                        text = stringResource(R.string.paste_pick_other),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            QuietButton(onClick = onCancel, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cancel))
            }
            PrimaryButton(onClick = onPaste, enabled = canPaste && !busy, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_paste_here))
            }
        }
    }
}

@Composable
fun ProgressBanner(progress: Progress, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.progress_working, progress.done.coerceAtMost(progress.total), progress.total) +
                    if (progress.current.isNotEmpty()) " · ${progress.current}" else "",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f),
            )
            QuietButton(onClick = onCancel, modifier = Modifier.heightIn(min = BarButtonHeight)) {
                Text(stringResource(R.string.action_cancel))
            }
        }
        LinearProgressIndicator(
            progress = { if (progress.total == 0) 0f else progress.done.toFloat() / progress.total },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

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

/** Name a new folder in the folder being browsed. The confirm button stays off until the name passes the pure checks. */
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
        title = { Text(stringResource(R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = {
                    field = it
                    onTextChange(it.text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                label = { Text(stringResource(R.string.new_folder_hint)) },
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
