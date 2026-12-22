package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.ui.theme.DangerButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import com.sonson.zettaiexplorer.domain.ComicCollection
import com.sonson.zettaiexplorer.domain.namespaceOfNone
import com.sonson.zettaiexplorer.ui.library.SectionMenuButton
import com.sonson.zettaiexplorer.domain.ComicStatus
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.browser.RenameDialog
import com.sonson.zettaiexplorer.domain.FileEntry
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.LocalResources
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.InputChip
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.shortcut.pinTargetOf
import com.sonson.zettaiexplorer.ui.shortcut.pinToHomeScreen
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

@Composable
fun ComicLibraryScreen(
    viewModel: ComicLibraryViewModel,
    onOpen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    /** Several comics to rename: the batch rename page takes them. */
    onBatchRename: (List<FileEntry>) -> Unit = {},
    /** Whether a comic is in the vault: it is then never pinned to the home screen. */
    inVault: (String) -> Boolean = { false },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.refresh() }
    var sheet by rememberSaveable { mutableStateOf(Sheet.None) }
    val content = state as? ComicLibraryState.Content
    var dialog by remember { mutableStateOf<CollectionDialog?>(null) }
    var actionsFor by remember { mutableStateOf<ComicCollection?>(null) }
    var ordering by remember { mutableStateOf(false) }
    // Inside a collection, Back goes up one step; a selection is dropped first (this handler is declared before it, so it comes second).
    BackHandler(enabled = content?.grouped == true && content.openCollection != null) { viewModel.openParent() }
    BackHandler(enabled = content?.selecting == true) { viewModel.clearSelection() }
    val snackbarHost = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            snackbarHost.showSnackbar(
                when (event) {
                    is ComicLibraryEvent.Trashed -> resources.getQuantityString(R.plurals.comic_library_trashed, event.count, event.count)
                    is ComicLibraryEvent.Erased -> resources.getQuantityString(R.plurals.comic_library_erased, event.count, event.count)
                    ComicLibraryEvent.RenameFailed -> resources.getString(R.string.rename_failed)
                    ComicLibraryEvent.CollectionNameTaken -> resources.getString(R.string.collection_name_taken)
                },
            )
        }
    }
    ComicLibraryContent(
        state = state,
        onOpen = onOpen,
        onOpenSettings = onOpenSettings,
        onRetry = viewModel::refresh,
        onToggleSelect = viewModel::toggleSelection,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onTag = {
            viewModel.loadFileTags()
            sheet = Sheet.Tag
        },
        onToggleFilter = viewModel::toggleFilter,
        onRename = { if ((content?.selection?.size ?: 0) > 1) onBatchRename(viewModel.pickedEntries()) else viewModel.requestRename() },
        onDelete = viewModel::requestDelete,
        onCollect = { sheet = Sheet.Collection },
        onOpenCollection = viewModel::openCollection,
        onUp = viewModel::openParent,
        onCollectionAction = { dialog = it },
        onCollectionLongClick = { actionsFor = it },
        onReorder = { ordering = true },
        onPin = content?.selection?.singleOrNull()?.let { path ->
            pinTargetOf(path, FileType.Comic, inVault(path))?.let { target ->
                {
                    if (!pinToHomeScreen(context, target)) scope.launch { snackbarHost.showSnackbar(resources.getString(R.string.pin_unsupported)) }
                }
            }
        },
        snackbarHost = snackbarHost,
    )
    if (ordering && content != null && content.grouped) {
        CollectionOrderSheet(
            collections = content.shownCollections,
            comics = if (content.openCollection != null) content.shownComics else emptyList(),
            ordered = content.ordered,
            onNudgeCollection = viewModel::nudgeCollection,
            onNudgeComic = viewModel::nudgeComic,
            onAutomatic = viewModel::useAutomaticOrder,
            onDismiss = { ordering = false },
        )
    }
    actionsFor?.let { target ->
        CollectionActionsSheet(
            collection = target,
            onRename = {
                actionsFor = null
                dialog = CollectionDialog.Rename(target)
            },
            onMove = {
                actionsFor = null
                dialog = CollectionDialog.Move(target)
            },
            onDelete = {
                actionsFor = null
                dialog = CollectionDialog.Delete(target)
            },
            onDismiss = { actionsFor = null },
        )
    }
    if (content != null && sheet == Sheet.Collection && content.selecting) {
        val open = content.trail.lastOrNull()?.takeIf { content.grouped }
        CollectionPickerSheet(
            title = R.string.collection_add_title,
            collections = content.collections,
            removeFrom = open?.name,
            createLabel = if (open != null) R.string.collection_new_inside else R.string.collection_new,
            onRemove = {
                viewModel.removePickedFromOpen()
                sheet = Sheet.None
            },
            onCreate = {
                viewModel.addPickedToNew(it)
                sheet = Sheet.None
            },
            onPick = { id ->
                id?.let(viewModel::addPickedTo)
                sheet = Sheet.None
            },
            onDismiss = { sheet = Sheet.None },
        )
    }
    if (content != null) when (val d = dialog) {
        null -> Unit
        is CollectionDialog.Rename -> CollectionNameDialog(
            title = R.string.collection_rename,
            initial = d.collection.name,
            confirm = R.string.action_rename,
            onConfirm = {
                viewModel.renameCollection(d.collection.id, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is CollectionDialog.Move -> CollectionPickerSheet(
            title = R.string.collection_move_title,
            collections = content.collections,
            skip = d.collection.id,
            topLevel = true,
            onPick = {
                viewModel.moveCollection(d.collection.id, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
        is CollectionDialog.Delete -> DeleteCollectionDialog(
            name = d.collection.name,
            onConfirm = {
                viewModel.deleteCollection(d.collection.id)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
    content?.rename?.let { prompt ->
        RenameDialog(prompt, viewModel::setRenameText, viewModel::confirmRename, viewModel::dismissRename)
    }
    if (content?.confirmDelete == true) {
        if (content.pickedInVault == 0) {
            DeleteDialog(content.selection.size, viewModel::confirmDelete, viewModel::dismissDelete, sizeBytes = viewModel.pickedSize())
        } else {
            // Comics of the vault never reach the trash, which lies outside it.
            AlertDialog(
                onDismissRequest = viewModel::dismissDelete,
                title = { Text(pluralStringResource(R.plurals.vault_erase_title, content.selection.size, content.selection.size)) },
                text = { Text(stringResource(if (content.pickedInVault == content.selection.size) R.string.vault_erase_body else R.string.comic_library_erase_mixed)) },
                confirmButton = { DangerButton(onClick = viewModel::confirmDelete) { Text(stringResource(R.string.action_delete)) } },
                dismissButton = { QuietButton(onClick = viewModel::dismissDelete) { Text(stringResource(R.string.action_cancel)) } },
            )
        }
    }
    if (content != null && sheet == Sheet.Tag && content.selecting) {
        TagDialog(
            allTags = content.allTags,
            checkOf = { tag ->
                when (content.carrying(tag)) {
                    0 -> ToggleableState.Off
                    content.selection.size -> ToggleableState.On
                    else -> ToggleableState.Indeterminate
                }
            },
            onToggle = viewModel::toggleTag,
            onCreate = viewModel::createTag,
            onDone = {
                sheet = Sheet.None
                viewModel.clearSelection()
            },
            tagged = content.tags.values,
            selectedCount = content.selection.size,
            carrying = content::carrying,
            fileTagCount = content.offered.values.flatten().distinct().size,
            fileTags = { fileTags(content, viewModel::takeFileTag) },
        )
    }
}

private enum class Sheet { None, Tag, Collection }

/** What the collection menu asks for; the dialog or sheet it opens lives in [ComicLibraryScreen]. */
internal sealed interface CollectionDialog {
    data class Rename(val collection: ComicCollection) : CollectionDialog
    data class Move(val collection: ComicCollection) : CollectionDialog
    data class Delete(val collection: ComicCollection) : CollectionDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComicLibraryContent(
    state: ComicLibraryState,
    onOpen: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onToggleSelect: (String) -> Unit = {},
    onSelectAll: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onTag: () -> Unit = {},
    onToggleFilter: (String) -> Unit = {},
    onRename: () -> Unit = {},
    onDelete: () -> Unit = {},
    onCollect: () -> Unit = {},
    onOpenCollection: (Long) -> Unit = {},
    onUp: () -> Unit = {},
    onCollectionAction: (CollectionDialog) -> Unit = {},
    onCollectionLongClick: (ComicCollection) -> Unit = {},
    onReorder: () -> Unit = {},
    /** Pins the one comic selected on the home screen; null when it cannot be (several selected, in the vault). */
    onPin: (() -> Unit)? = null,
    snackbarHost: SnackbarHostState = SnackbarHostState(),
) {
    val content = state as? ComicLibraryState.Content
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            if (content?.selecting == true) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Same order as the explorer's bar: the frequent actions first, the destructive one alone on the far right.
                    if (content.changeable) SecondaryButton(onClick = onRename) { Text(stringResource(R.string.action_rename)) }
                    PrimaryButton(onClick = onTag) { Text(stringResource(R.string.tags_title)) }
                    SecondaryButton(onClick = onCollect) { Text(stringResource(R.string.collection_button)) }
                    Spacer(Modifier.weight(1f))
                    // Also for the comics of the vault (deleted for good, the dialog says so); only the rename is closed to them.
                    QuietButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        topBar = {
            if (content?.selecting == true) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, content.selection.size, content.selection.size), maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = {
                        if (onPin != null) IconButton(onClick = onPin) { Icon(Glyphs.Home, contentDescription = stringResource(R.string.action_pin_home)) }
                        TextButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) }
                    },
                )
            } else TopAppBar(
                title = {
                    val status = content?.status ?: ComicStatus.All
                    val open = content?.trail?.lastOrNull()?.takeIf { content.grouped }
                    Text(
                        open?.name ?: stringResource(
                            when {
                                content?.view == ComicView.Collections && status == ComicStatus.All -> R.string.comic_view_collections
                                content?.view == ComicView.Uncollected && status == ComicStatus.All -> R.string.comic_view_uncollected
                                status == ComicStatus.All -> R.string.comic_library_title
                                else -> status.label()
                            },
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (content?.grouped == true && content.openCollection != null) {
                        IconButton(onClick = onUp) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up)) }
                    } else SectionMenuButton()
                },
                actions = {
                    content?.takeIf { it.grouped }?.let { grouped ->
                        val canOrder = grouped.shownCollections.size + (if (grouped.openCollection != null) grouped.shownComics.size else 0) > 1
                        CollectionMenu(grouped.trail.lastOrNull(), canOrder, onCollectionAction, onReorder)
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (content != null && content.filter.isNotEmpty()) FilterRow(content.filter, onToggleFilter)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    ComicLibraryState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    ComicLibraryState.Failed -> Message(R.string.comic_library_error, R.string.audio_retry, onRetry)
                    is ComicLibraryState.Content ->
                        if (state.all.isEmpty()) {
                            Message(R.string.comic_library_empty, R.string.audio_open_settings, onOpenSettings)
                        } else if (state.shownComics.isEmpty() && state.shownCollections.isEmpty()) {
                            val inside = state.grouped && state.openCollection != null
                            Text(
                                stringResource(
                                    when {
                                        inside -> R.string.collection_empty
                                        state.grouped -> R.string.collection_none_yet
                                        state.uncollectedOnly -> R.string.comic_all_in_collections
                                        else -> R.string.comic_none_here
                                    },
                                ),
                                Modifier.align(Alignment.Center).padding(32.dp),
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            Wall(state, onOpen, onToggleSelect, onOpenCollection, onCollectionLongClick)
                        }
                }
            }
        }
    }
}

/** The open collection's actions (rename, move, delete) and, where there is more than one thing to order, Reorder. A new collection is made from a selection, never empty. */
@Composable
private fun CollectionMenu(open: ComicCollection?, canReorder: Boolean, onAction: (CollectionDialog) -> Unit, onReorder: () -> Unit) {
    if (open == null && !canReorder) return
    var expanded by remember { mutableStateOf(false) }
    fun pick(action: () -> Unit) {
        expanded = false
        action()
    }
    IconButton(onClick = { expanded = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_options)) }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        if (canReorder) DropdownMenuItem(text = { Text(stringResource(R.string.collection_reorder)) }, onClick = { pick(onReorder) })
        if (open != null) {
            DropdownMenuItem(text = { Text(stringResource(R.string.collection_rename)) }, onClick = { pick { onAction(CollectionDialog.Rename(open)) } })
            DropdownMenuItem(text = { Text(stringResource(R.string.collection_move)) }, onClick = { pick { onAction(CollectionDialog.Move(open)) } })
            DropdownMenuItem(text = { Text(stringResource(R.string.collection_delete)) }, onClick = { pick { onAction(CollectionDialog.Delete(open)) } })
        }
    }
}

/** The tags the wall is narrowed by; a tap on one lets it go. */
@Composable
private fun FilterRow(filter: Set<String>, onRemove: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filter.forEach { tag ->
            InputChip(
                selected = true,
                onClick = { onRemove(tag) },
                label = { Text(namespaceOfNone(tag)?.let { stringResource(R.string.tag_none_of, it) } ?: tag) },
                trailingIcon = { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.comic_filter_remove), modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun Wall(state: ComicLibraryState.Content, onOpen: (String) -> Unit, onToggleSelect: (String) -> Unit, onOpenCollection: (Long) -> Unit, onCollectionLongClick: (ComicCollection) -> Unit) {
    // While selecting, a tap picks or drops; a long press starts.
    val onClick: (String) -> Unit = { if (state.selecting) onToggleSelect(it) else onOpen(it) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 108.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.shownCollections, key = { "collection:${it.id}" }) { collection ->
            val (cover, count) = remember(collection, state.comics, state.collections) { state.coverOf(collection) }
            CollectionCell(collection, cover, count, Modifier, onLongClick = { onCollectionLongClick(collection) }) { onOpenCollection(collection.id) }
        }
        items(state.shownComics, key = { it.path }) { comic -> Cell(comic, state.progress[comic.path], comic.path in state.selection, state.selecting, Modifier, onClick, onToggleSelect) }
    }
}

@Composable
private fun Message(text: Int, action: Int, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Glyphs.Book, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        TextButton(onClick = onAction) { Text(stringResource(action)) }
    }
}

@Preview
@Composable
private fun ComicLibraryPreview() {
    ZettaiExplorerTheme {
        ComicLibraryContent(
            ComicLibraryState.Content(listOf(IndexedComic("/s/Saga 1.cbz", 1, 0), IndexedComic("/s/Saga 2.cbz", 1, 0)), ComicSort.Name),
            {}, {}, {},
        )
    }
}
