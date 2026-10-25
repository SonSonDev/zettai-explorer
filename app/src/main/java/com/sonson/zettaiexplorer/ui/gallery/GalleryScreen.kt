package com.sonson.zettaiexplorer.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.SelectionBar
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import com.sonson.zettaiexplorer.ui.browser.shareFiles
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import kotlinx.coroutines.launch
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What the Gallery's screen can ask for; a bundle so the stateless content stays previewable. */
data class GalleryActions(
    val onBack: () -> Unit = {},
    val onFilter: (GalleryFilter) -> Unit = {},
    val onView: (GalleryView) -> Unit = {},
    val onOpenFolder: (String) -> Unit = {},
    val onCloseFolder: () -> Unit = {},
    val onFavouritesOnly: () -> Unit = {},
    val onTagFilter: (String) -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onToggleSelect: (String) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onFavourite: () -> Unit = {},
    val onTags: () -> Unit = {},
    val onToggleTag: (String) -> Unit = {},
    val onCreateTag: (String) -> Unit = {},
    val onCloseTags: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** The Gallery's timeline: every photo, GIF and video, newest first, under one header per day. */
@Composable
fun GalleryScreen(viewModel: GalleryViewModel, onOpenMedia: (String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val shareFailed = stringResource(R.string.share_failed)
    val undo = stringResource(R.string.action_undo)

    // The media index and the disk change while the app is away: read again every time the screen opens.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    // Back leaves the selection first, then the folder or the collection that is open.
    BackHandler(enabled = state.selecting || state.selectingFolders || state.folder != null || state.collection != null) {
        when {
            state.selecting -> viewModel.clearSelection()
            state.selectingFolders -> viewModel.collections.clearFolders()
            state.folder != null -> viewModel.closeFolder()
            else -> viewModel.closeCollection()
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GalleryEvent.Deleted -> {
                    val result = snackbar.showSnackbar(
                        message = resources.getQuantityString(R.plurals.deleted_to_trash, event.count, event.count),
                        actionLabel = undo,
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.items)
                }
                is GalleryEvent.DeleteFailed ->
                    snackbar.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
                is GalleryEvent.AddedToCollection -> snackbar.showSnackbar(resources.getString(R.string.collections_added, event.name))
            }
        }
    }

    val collections = viewModel.collections
    val collectionActions = CollectionActions(
        onToggleFolder = collections::toggleFolder,
        onClearFolders = collections::clearFolders,
        onAddToCollection = collections::openAddDialog,
        onPickCollection = collections::addSelectionTo,
        onCreateWithSelection = collections::createWithSelection,
        onNewCollection = collections::openNewDialog,
        onCreateEmpty = collections::createEmpty,
        onOpenCollection = viewModel::openCollection,
        onCloseCollection = viewModel::closeCollection,
        onManage = collections::openManage,
        onRename = collections::rename,
        onRemoveFolder = collections::removeFolder,
        onRequestDelete = collections::requestDelete,
        onConfirmDelete = collections::confirmDelete,
        onDismiss = collections::dismissDialog,
        onPickFolder = collections::openPicker,
        onPickerOpen = collections::pickerOpen,
        onPickerUp = collections::pickerUp,
        onPickerToggle = collections::pickerToggleCurrent,
        onPickerClose = collections::closePicker,
    )
    GalleryContent(
        state = state,
        snackbar = snackbar,
        collectionActions = collectionActions,
        actions = GalleryActions(
            onBack = onBack,
            onFilter = viewModel::setFilter,
            onView = viewModel::setView,
            onOpenFolder = viewModel::openFolder,
            onCloseFolder = viewModel::closeFolder,
            onFavouritesOnly = viewModel::toggleFavouritesOnly,
            onTagFilter = viewModel::toggleTagFilter,
            onOpen = { path -> if (state.selecting) viewModel.toggleSelection(path) else onOpenMedia(path) },
            onToggleSelect = viewModel::toggleSelection,
            onClearSelection = viewModel::clearSelection,
            onSelectAll = viewModel::selectAll,
            onShare = {
                val files = state.entries.filter { it.path in state.selection }.map { File(it.path) }
                if (!shareFiles(context, files)) scope.launch { snackbar.showSnackbar(shareFailed) }
            },
            onFavourite = viewModel::toggleFavourite,
            onTags = viewModel::openTagDialog,
            onToggleTag = viewModel::toggleTag,
            onCreateTag = viewModel::createTag,
            onCloseTags = viewModel::closeTagDialog,
            onDelete = viewModel::deleteSelection,
            onRetry = viewModel::refresh,
        ),
    )
    if (state.tagging) TagDialog(state.allTags, state::tagCheck, viewModel::toggleTag, viewModel::createTag, viewModel::closeTagDialog)
    GalleryDialogs(state, collectionActions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GalleryContent(
    state: GalleryState,
    snackbar: SnackbarHostState,
    actions: GalleryActions,
    collectionActions: CollectionActions = CollectionActions(),
) {
    Scaffold(
        topBar = {
            if (state.selectingFolders) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, state.folderSelection.size, state.folderSelection.size)) },
                    navigationIcon = {
                        IconButton(onClick = collectionActions.onClearFolders) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                )
            } else if (state.selecting) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size)) },
                    navigationIcon = {
                        IconButton(onClick = actions.onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = { TextButton(onClick = actions.onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else {
                val openCollection = state.openCollection
                TopAppBar(
                    title = { Text(state.folder?.substringAfterLast('/') ?: openCollection?.name ?: stringResource(R.string.gallery_title)) },
                    navigationIcon = {
                        val back = when {
                            state.folder != null -> actions.onCloseFolder
                            openCollection != null -> collectionActions.onCloseCollection
                            else -> actions.onBack
                        }
                        IconButton(onClick = back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                        }
                    },
                    actions = {
                        if (openCollection != null && state.folder == null) {
                            IconButton(onClick = { collectionActions.onManage(openCollection.id) }) {
                                Icon(Glyphs.Pencil, contentDescription = stringResource(R.string.collections_manage))
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (state.selectingFolders) {
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp)) {
                        BarAction(Glyphs.Gallery, R.string.collections_action, MaterialTheme.colorScheme.onSurface, onClick = collectionActions.onAddToCollection)
                    }
                }
            } else if (state.selecting) {
                SelectionBar(
                    canRename = false,
                    canShare = true,
                    starred = state.selectionStarred,
                    onFavourite = actions.onFavourite,
                    onTags = actions.onTags,
                    onCut = {},
                    onCopy = {},
                    onRename = {},
                    onShare = actions.onShare,
                    onDelete = actions.onDelete,
                    clipboardActions = false,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(top = inner.calculateTopPadding())) {
            if (state.folder == null && state.collection == null && !state.selecting && !state.selectingFolders) {
                ViewSelector(state.view, actions.onView)
            }
            FilterRow(state, actions)
            val foldersShown = state.view == GalleryView.Folders && state.folder == null
            val collectionsShown = state.view == GalleryView.Collections && state.collection == null
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.failed -> Message(R.string.gallery_error, Glyphs.FolderOff, R.string.action_retry, actions.onRetry)
                    collectionsShown -> CollectionGrid(state.summaries, inner.calculateBottomPadding(), collectionActions)
                    foldersShown && state.folders.isEmpty() -> Message(R.string.gallery_empty, Glyphs.Gallery, null, actions.onRetry)
                    foldersShown -> FolderGrid(
                        folders = state.folders,
                        selection = state.folderSelection,
                        bottomInset = inner.calculateBottomPadding(),
                        onOpen = { path -> if (state.selectingFolders) collectionActions.onToggleFolder(path) else actions.onOpenFolder(path) },
                        onToggle = collectionActions.onToggleFolder,
                    )
                    state.groups.isEmpty() -> Message(
                        if (state.collection != null) R.string.collections_empty_inside else R.string.gallery_empty,
                        Glyphs.Gallery,
                        null,
                        actions.onRetry,
                    )
                    else -> Timeline(state, inner.calculateBottomPadding(), actions)
                }
            }
        }
    }
}

/** Timeline, Folders or Collections: the ways to look at the same media. */
@Composable
private fun ViewSelector(selected: GalleryView, onSelect: (GalleryView) -> Unit) {
    val views = GalleryView.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        views.forEachIndexed { index, view ->
            SegmentedButton(
                selected = view == selected,
                onClick = { onSelect(view) },
                shape = SegmentedButtonDefaults.itemShape(index, views.size),
            ) {
                Text(
                    stringResource(
                        when (view) {
                            GalleryView.Timeline -> R.string.gallery_view_timeline
                            GalleryView.Folders -> R.string.gallery_view_folders
                            GalleryView.Collections -> R.string.gallery_view_collections
                        },
                    ),
                )
            }
        }
    }
}

/** The kind of media, then "favourites only", then one chip per tag in use; all scroll sideways when they do not fit. */
@Composable
private fun FilterRow(state: GalleryState, actions: GalleryActions) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GalleryFilter.entries.forEach { filter ->
            FilterChip(selected = filter == state.filter, onClick = { actions.onFilter(filter) }, label = { Text(stringResource(filter.label())) })
        }
        FilterChip(
            selected = state.favouritesOnly,
            onClick = actions.onFavouritesOnly,
            label = { Text(stringResource(R.string.shortcut_favourites)) },
            leadingIcon = { Icon(Glyphs.StarOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        state.allTags.forEach { tag ->
            FilterChip(
                selected = state.tagFilter?.let { sameTag(it, tag) } == true,
                onClick = { actions.onTagFilter(tag) },
                label = { Text("#$tag") },
            )
        }
    }
}

private fun GalleryFilter.label(): Int = when (this) {
    GalleryFilter.All -> R.string.gallery_filter_all
    GalleryFilter.Photos -> R.string.gallery_filter_photos
    GalleryFilter.Videos -> R.string.gallery_filter_videos
}

@Composable
private fun Timeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    val style = LocalUiStyle.current
    val dayFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing),
    ) {
        state.groups.forEach { group -> dayItems(group, state, dayFormat, actions) }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.dayItems(
    group: DayGroup,
    state: GalleryState,
    dayFormat: DateTimeFormatter,
    actions: GalleryActions,
) {
    item(key = "day-${group.day.toEpochDay()}", span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text = group.day.format(dayFormat),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 2.dp).semantics { heading() },
        )
    }
    items(group.entries, key = { it.path }) { entry ->
        GalleryCell(
            entry = entry,
            selected = entry.path in state.selection,
            starred = entry.path in state.favourites,
            onClick = { actions.onOpen(entry.path) },
            onLongClick = { actions.onToggleSelect(entry.path) },
        )
    }
}

/** A square thumbnail; a video carries a small play mark, a favourite a star, a selected one a check. The file name is read aloud. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryCell(entry: FileEntry, selected: Boolean, starred: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val style = LocalUiStyle.current
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(style.badgeCorner))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected },
    ) {
        AsyncImage(
            model = File(entry.path),
            contentDescription = entry.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (entry.type == FileType.Video) {
            // On a disc of the surface colour so the mark reads over any picture.
            Box(
                Modifier.align(Alignment.BottomStart).padding(4.dp).size(22.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Glyphs.Video, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
            }
        }
        if (selected) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (starred) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = stringResource(R.string.action_favourite),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun Message(text: Int, icon: ImageVector, actionLabel: Int?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null) TextButton(onClick = onAction) { Text(stringResource(actionLabel)) }
    }
}
