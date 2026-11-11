package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.FieldActionButton
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.styledRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.text.input.ImeAction
import com.sonson.zettaiexplorer.ui.theme.ModalSheet
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.CollectionSummary
import com.sonson.zettaiexplorer.domain.GalleryCollection
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.ui.settings.FolderPickerDialog
import com.sonson.zettaiexplorer.ui.settings.PickerTexts
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File

/** What the collections part of the Gallery can ask for; a bundle so the stateless content stays previewable. */
data class CollectionActions(
    val onToggleFolder: (String) -> Unit = {},
    val onClearFolders: () -> Unit = {},
    val onAddToCollection: () -> Unit = {},
    val onPickCollection: (Long) -> Unit = {},
    val onCreateWithSelection: (String) -> Unit = {},
    val onNewCollection: () -> Unit = {},
    val onCreateEmpty: (String) -> Unit = {},
    val onOpenCollection: (Long) -> Unit = {},
    val onCloseCollection: () -> Unit = {},
    val onManage: (Long) -> Unit = {},
    val onRename: (Long, String) -> Unit = { _, _ -> },
    val onRemoveFolder: (Long, String) -> Unit = { _, _ -> },
    val onRequestDelete: (Long) -> Unit = {},
    val onConfirmDelete: (Long) -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onPickFolder: () -> Unit = {},
    val onPickerOpen: (File) -> Unit = {},
    val onPickerToggle: () -> Unit = {},
    val onPickerClose: () -> Unit = {},
    val onPickerCreateFolder: (String) -> Unit = {},
    val onPickerCreateEdited: () -> Unit = {},
)

// A move or a copy marks nothing and has no "remove" (the strings are the collection's, never shown).
private val MovePickerTexts = PickerTexts(R.string.transfer_move_title, R.string.collections_picker_mark, R.string.transfer_move_here, R.string.collections_picker_remove, named = true)
private val CopyPickerTexts = PickerTexts(R.string.transfer_copy_title, R.string.collections_picker_mark, R.string.transfer_copy_here, R.string.collections_picker_remove, named = true)

private val CollectionPickerTexts = PickerTexts(
    R.string.collections_picker_title,
    R.string.collections_picker_mark,
    R.string.collections_picker_add,
    R.string.collections_picker_remove,
)

/** The collections as cards (cover, name, folders and items), under a button that makes a new one. */
@Composable
internal fun CollectionGrid(summaries: List<CollectionSummary>, bottomInset: Dp, actions: CollectionActions) {
    val style = LocalUiStyle.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize + 40.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, top = 8.dp, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing * 2),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing * 3),
    ) {
        item(key = "new", span = { GridItemSpan(maxLineSpan) }) {
            SecondaryButton(onClick = actions.onNewCollection, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.collections_new))
            }
        }
        if (summaries.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.collections_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(summaries, key = { it.collection.id }) { summary -> CollectionCard(summary, onClick = { actions.onOpenCollection(summary.collection.id) }) }
    }
}

@Composable
private fun CollectionCard(summary: CollectionSummary, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(style.badgeCorner))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val cover = summary.cover
            if (cover != null) {
                AsyncImage(model = File(cover.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Glyphs.Gallery, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
            }
        }
        Text(
            text = summary.collection.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        val folders = pluralStringResource(R.plurals.collections_folders, summary.collection.folders.size, summary.collection.folders.size)
        val items = pluralStringResource(R.plurals.gallery_items, summary.itemCount, summary.itemCount)
        Text(
            text = "$folders · $items",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The dialog the Gallery is showing, if any, and the folder picker over the "manage" dialog. */
@Composable
internal fun GalleryDialogs(state: GalleryState, actions: CollectionActions) {
    when (val dialog = state.dialog) {
        null -> Unit
        GalleryDialog.AddToCollection -> AddToCollectionDialog(state.collections, actions)
        GalleryDialog.NewCollection -> NameDialog(
            title = R.string.collections_new,
            initial = "",
            confirm = R.string.collections_create,
            onConfirm = actions.onCreateEmpty,
            onDismiss = actions.onDismiss,
        )
        is GalleryDialog.Manage -> state.collections.firstOrNull { it.id == dialog.id }?.let { collection ->
            ManageCollectionPage(collection, dialog.renameRefused, actions)
        }
        is GalleryDialog.ConfirmDelete -> AlertDialog(
            onDismissRequest = actions.onDismiss,
            title = { Text(stringResource(R.string.collections_delete_title)) },
            text = { Text(stringResource(R.string.collections_delete_body)) },
            confirmButton = {
                PrimaryButton(onClick = { actions.onConfirmDelete(dialog.id) }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { QuietButton(onClick = actions.onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    val managed = (state.dialog as? GalleryDialog.Manage)?.id?.let { id -> state.collections.firstOrNull { it.id == id } }
    state.picker?.let { picker ->
        FolderPickerDialog(
            state = picker,
            marked = managed?.folders.orEmpty().toSet(),
            onOpen = actions.onPickerOpen,
            onToggle = actions.onPickerToggle,
            onClose = actions.onPickerClose,
            onStorages = actions.onPickFolder,
            recents = if (state.transfer != null) state.recentDestinations else emptyList(),
            onCreateFolder = actions.onPickerCreateFolder,
            onCreateEdited = actions.onPickerCreateEdited,
            texts = when (state.transfer) {
                ClipboardMode.Cut -> MovePickerTexts
                ClipboardMode.Copy -> CopyPickerTexts
                null -> CollectionPickerTexts
            },
        )
    }
}

/** A text field with a confirm button: used to name a new collection. */
@Composable
private fun NameDialog(title: Int, initial: String, confirm: Int, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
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

/**
 * Choose a collection for the selected folders, or name a new one: a panel from the bottom, the collections as rows on the explorer's look
 * and, under them, a field with its square "+" button for a new name (the keyboard's Done creates too).
 */
@Composable
private fun AddToCollectionDialog(collections: List<GalleryCollection>, actions: CollectionActions) {
    var typed by remember { mutableStateOf("") }
    val style = LocalUiStyle.current
    val canCreate = typed.isNotBlank()
    ModalSheet(onDismiss = actions.onDismiss) {
        Column(Modifier.imePadding()) {
            Text(
                stringResource(R.string.collections_add_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            HorizontalDivider(Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(collections, key = { it.id }) { collection ->
                    Row(
                        Modifier
                            .styledRow(selected = false)
                            .clickable(role = Role.Button) { actions.onPickCollection(collection.id) }
                            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) {
                            Icon(Glyphs.Gallery, contentDescription = null, tint = LocalTypeTints.current.image, modifier = Modifier.size(24.dp))
                        }
                        Text(collection.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // "Or" only makes sense after a list of collections to choose from.
            Text(
                stringResource(if (collections.isEmpty()) R.string.collections_new else R.string.collections_add_or_create),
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
                    keyboardActions = KeyboardActions(onDone = { if (canCreate) actions.onCreateWithSelection(typed) }),
                )
                FieldActionButton(
                    onClick = { actions.onCreateWithSelection(typed) },
                    icon = Icons.Default.Add,
                    contentDescription = stringResource(R.string.collections_create),
                    enabled = canCreate,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                QuietButton(onClick = actions.onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    }
}

/**
 * Managing a collection is a page, not a dialog (docs/DESIGN.md, "Modals": a modal serves one decision, and this has a name, a list and
 * three actions): a full-screen layer with its own bar and Back, over the Gallery, so the folder picker and the delete question still open
 * above it. The name has its square "check" button attached to it; the folders are rows with their own remove button; "Add a folder" is
 * the one action in the content; deleting is at the very end, alone, in the destructive style.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageCollectionPage(collection: GalleryCollection, renameRefused: Boolean, actions: CollectionActions) {
    var typed by remember(collection.id) { mutableStateOf(collection.name) }
    val canRename = typed.isNotBlank() && typed != collection.name
    Dialog(
        onDismissRequest = actions.onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // This page has its own window: its status bar icons follow the page colour (dark on paper, light on sumi), not the window's default.
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = light }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(R.string.collections_manage), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        navigationIcon = {
                            IconButton(onClick = actions.onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.collections_close))
                            }
                        },
                    )
                },
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                LazyColumn(Modifier.widthIn(max = 640.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item(key = "name") {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                OutlinedTextField(
                                    value = typed,
                                    onValueChange = { typed = it },
                                    label = { Text(stringResource(R.string.collections_name_label)) },
                                    singleLine = true,
                                    isError = renameRefused,
                                    supportingText = if (renameRefused) ({ Text(stringResource(R.string.collections_manage_name_taken)) }) else null,
                                    modifier = Modifier.weight(1f),
                                )
                                FieldActionButton(
                                    onClick = { actions.onRename(collection.id, typed) },
                                    icon = Icons.Default.Check,
                                    contentDescription = stringResource(R.string.collections_rename),
                                    enabled = canRename,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                    item(key = "folders-title") {
                        Text(
                            pluralStringResource(R.plurals.collections_folders_title, collection.folders.size, collection.folders.size),
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (collection.folders.isEmpty()) {
                        item(key = "no-folder") {
                            Text(
                                stringResource(R.string.collections_no_folder),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(collection.folders, key = { it }) { folder -> CollectionFolderRow(folder) { actions.onRemoveFolder(collection.id, folder) } }
                    item(key = "add") {
                        SecondaryButton(onClick = actions.onPickFolder, modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                            Text(stringResource(R.string.collections_add_folder))
                        }
                    }
                    item(key = "delete") {
                        HorizontalDivider(Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        DangerButton(
                            onClick = { actions.onRequestDelete(collection.id) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        ) { Text(stringResource(R.string.collections_delete)) }
                    }
                }
                }
            }
        }
    }
}

/** A folder of a collection: its name, the folder it lies in, and a button that takes it out (the files are not touched). */
@Composable
private fun CollectionFolderRow(folder: String, onRemove: () -> Unit) {
    val style = LocalUiStyle.current
    Row(
        Modifier.styledRow(selected = false).padding(start = style.rowHorizontalPadding, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) {
            Icon(Glyphs.Folder, contentDescription = null, tint = LocalTypeTints.current.folder, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(folder.substringAfterLast('/'), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                folder.substringBeforeLast('/', ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.collections_remove_folder))
        }
    }
}
