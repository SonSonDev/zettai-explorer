package com.sonson.zettaiexplorer.ui.tags

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.TagChange
import com.sonson.zettaiexplorer.domain.TagGroup
import com.sonson.zettaiexplorer.ui.browser.GroupTitle
import com.sonson.zettaiexplorer.ui.browser.styledTag
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import androidx.compose.foundation.text.KeyboardOptions

@Composable
fun ManageTagsScreen(viewModel: ManageTagsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ManageTagsContent(
        state = state,
        onBack = onBack,
        onQuery = viewModel::setQuery,
        onToggle = viewModel::toggle,
        onClearSelection = viewModel::clearSelection,
        onMerge = viewModel::askMerge,
        onRename = viewModel::askRename,
        onRenameGroup = viewModel::askRenameNamespace,
        onDelete = viewModel::askDelete,
    )
    state.dialog?.let { ManageDialogHost(it, viewModel::setText, viewModel::confirm, viewModel::dismiss) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageTagsContent(
    state: ManageTagsState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onToggle: (String) -> Unit,
    onClearSelection: () -> Unit,
    onMerge: () -> Unit,
    onRename: (String) -> Unit,
    onRenameGroup: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val picking = state.selection.isNotEmpty()
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (picking) pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size)
                        else stringResource(R.string.manage_tags_title),
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = if (picking) onClearSelection else onBack) {
                        Icon(
                            if (picking) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(if (picking) R.string.action_cancel else R.string.action_up),
                        )
                    }
                },
                actions = {
                    if (picking) QuietButton(onClick = onMerge, enabled = state.selection.size >= 2) { Text(stringResource(R.string.manage_tags_merge)) }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (state.total > 0) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    label = { Text(stringResource(R.string.manage_tags_filter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
            }
            when {
                !state.loaded -> Unit
                state.total == 0 -> Message(R.string.manage_tags_empty)
                state.groups.isEmpty() -> Message(R.string.manage_tags_empty_filter)
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    state.groups.forEach { group ->
                        item(key = "group:${group.namespace}") { GroupHeader(group, onRenameGroup) }
                        items(group.tags, key = { "tag:$it" }) { tag ->
                            TagRow(tag, state.usage[tag] ?: 0, tag in state.selection, onToggle, onRename, onDelete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: Int) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

/** A namespace's title; its menu renames the whole group (not offered for the plain tags). */
@Composable
private fun GroupHeader(group: TagGroup, onRenameGroup: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            GroupTitle(group.namespace.ifEmpty { stringResource(R.string.tags_others) }, count = group.tags.size)
        }
        if (group.namespace.isNotEmpty()) {
            Menu { close ->
                DropdownMenuItem(text = { Text(stringResource(R.string.manage_tags_rename_group)) }, onClick = { close(); onRenameGroup(group.namespace) })
            }
        }
    }
}

@Composable
private fun TagRow(
    tag: String,
    items: Int,
    picked: Boolean,
    onToggle: (String) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggle(tag) }.padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.padding(8.dp))
        Text(styledTag(tag), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(pluralStringResource(R.plurals.manage_tags_items, items, items), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Menu { close ->
            DropdownMenuItem(text = { Text(stringResource(R.string.action_rename)) }, onClick = { close(); onRename(tag) })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                onClick = { close(); onDelete(tag) },
            )
        }
    }
}

/** The "more" button and its menu; [items] gets a function that closes it. */
@Composable
private fun Menu(items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.manage_tags_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items { open = false } }
    }
}

@Composable
private fun ManageDialogHost(dialog: ManageDialog, onText: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    when (dialog) {
        is ManageDialog.Rename -> NameDialog(
            title = stringResource(R.string.manage_tags_rename_title),
            text = dialog.text,
            ok = dialog.change != null,
            confirmLabel = R.string.action_rename,
            onText = onText, onConfirm = onConfirm, onDismiss = onDismiss,
        ) {
            when {
                dialog.change?.merges == true -> Note(stringResource(R.string.manage_tags_will_merge))
                dialog.change != null -> Note(pluralStringResource(R.plurals.manage_tags_items, dialog.items, dialog.items))
            }
        }
        is ManageDialog.RenameNamespace -> NameDialog(
            title = stringResource(R.string.manage_tags_rename_group_title, dialog.namespace),
            text = dialog.text,
            ok = dialog.changes.isNotEmpty(),
            confirmLabel = R.string.action_rename,
            onText = onText, onConfirm = onConfirm, onDismiss = onDismiss,
        ) {
            if (dialog.changes.isNotEmpty()) {
                Note(pluralStringResource(R.plurals.manage_tags_group_changes, dialog.changes.size, dialog.changes.size))
                if (dialog.changes.any(TagChange::merges)) Note(stringResource(R.string.manage_tags_group_merges))
            }
        }
        is ManageDialog.Merge -> NameDialog(
            title = stringResource(R.string.manage_tags_merge_title),
            text = dialog.text,
            ok = dialog.target != null,
            confirmLabel = R.string.manage_tags_merge,
            onText = onText, onConfirm = onConfirm, onDismiss = onDismiss,
        ) {
            Note(pluralStringResource(R.plurals.manage_tags_merge_body, dialog.items, dialog.items))
        }
        is ManageDialog.Delete -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.manage_tags_delete_title, dialog.name)) },
            text = {
                Column {
                    Note(pluralStringResource(R.plurals.manage_tags_delete_body, dialog.items, dialog.items))
                    Note(stringResource(R.string.manage_tags_files_untouched))
                }
            },
            confirmButton = { DangerButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
}

/** A dialog with one text field, [notes] under it saying what confirming does. */
@Composable
private fun NameDialog(
    title: String,
    text: String,
    ok: Boolean,
    confirmLabel: Int,
    onText: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    notes: @Composable () -> Unit,
) {
    val focus = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = onText,
                    label = { Text(stringResource(R.string.manage_tags_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (ok) onConfirm() }),
                )
                notes()
            }
        },
        confirmButton = { PrimaryButton(onClick = onConfirm, enabled = ok) { Text(stringResource(confirmLabel)) } },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val previewUsage = mapOf("artist:Ann-Lee" to 12, "artist:Aoi" to 3, "parody:demo" to 1, "color" to 7)
private val previewState = ManageTagsState(
    loaded = true,
    groups = listOf(
        TagGroup("artist", listOf("artist:Ann-Lee", "artist:Aoi")),
        TagGroup("parody", listOf("parody:demo")),
        TagGroup("", listOf("color")),
    ),
    usage = previewUsage,
    total = 4,
    selection = setOf("artist:Aoi"),
)

@Preview(showBackground = true, heightDp = 560)
@Composable
private fun ManageTagsPreview() {
    ZettaiExplorerTheme(darkTheme = false) { ManageTagsContent(previewState, {}, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 560)
@Composable
private fun ManageTagsDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { ManageTagsContent(previewState, {}, {}, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun ManageTagsEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) { ManageTagsContent(ManageTagsState(loaded = true), {}, {}, {}, {}, {}, {}, {}, {}) }
}
