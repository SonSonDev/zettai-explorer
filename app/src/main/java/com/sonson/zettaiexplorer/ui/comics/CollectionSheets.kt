package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicCollection
import com.sonson.zettaiexplorer.domain.flattened
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.FieldActionButton
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ModalSheet
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton

/** A text field with a confirm button: names a new collection or renames one. */
@Composable
internal fun CollectionNameDialog(title: Int, initial: String, confirm: Int, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var typed by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(R.string.collections_name_label)) },
                singleLine = true,
            )
        },
        confirmButton = { PrimaryButton(onClick = { onConfirm(typed) }, enabled = typed.isNotBlank()) { Text(stringResource(confirm)) } },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun DeleteCollectionDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.collection_delete_title, name)) },
        text = { Text(stringResource(R.string.collection_delete_body)) },
        confirmButton = { DangerButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * A panel from the bottom listing the collections as an indented tree. [skip] leaves out a collection and what is below it (it cannot go
 * into itself); [topLevel] adds a "Top level" row (to move a collection out); [removeFrom] adds a row that takes the picked comics out of
 * the open collection; [onCreate] adds a field that makes a new collection (with the picked comics in it) where the user is.
 */
@Composable
internal fun CollectionPickerSheet(
    title: Int,
    collections: List<ComicCollection>,
    skip: Long? = null,
    topLevel: Boolean = false,
    removeFrom: String? = null,
    createLabel: Int = R.string.collection_new,
    onRemove: () -> Unit = {},
    onCreate: ((String) -> Unit)? = null,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val rows = remember(collections, skip) { collections.flattened(skip) }
    ModalSheet(onDismiss = onDismiss) {
        Column(Modifier.imePadding()) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                if (removeFrom != null) item(key = "remove") { PickerRow(stringResource(R.string.collection_remove_from, removeFrom), 0, onRemove) }
                if (topLevel) item(key = "top") { PickerRow(stringResource(R.string.collection_top_level), 0) { onPick(null) } }
                items(rows, key = { it.first.id }) { (collection, depth) -> PickerRow(collection.name, depth) { onPick(collection.id) } }
            }
            if (onCreate != null) {
                Text(
                    stringResource(createLabel),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text(stringResource(R.string.collections_name_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) onCreate(typed) }),
                    )
                    FieldActionButton(
                        onClick = { onCreate(typed) },
                        icon = Icons.Default.Add,
                        contentDescription = stringResource(R.string.collection_create),
                        enabled = typed.isNotBlank(),
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    }
}

@Composable
private fun PickerRow(label: String, depth: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(start = 16.dp + 20.dp * depth, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Stack, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What a long press on a collection offers: the same three actions as the menu of an open collection, without opening it. */
@Composable
internal fun CollectionActionsSheet(collection: ComicCollection, onRename: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    ModalSheet(onDismiss = onDismiss) {
        Column {
            Text(collection.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            ActionRow(R.string.collection_rename, MaterialTheme.colorScheme.onSurface, onRename)
            ActionRow(R.string.collection_move, MaterialTheme.colorScheme.onSurface, onMove)
            // The destructive one is alone at the end, in the error colour, like everywhere else.
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ActionRow(R.string.collection_delete, MaterialTheme.colorScheme.error, onDelete)
            Box(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun ActionRow(label: Int, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, color = color)
    }
}
