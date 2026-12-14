package com.sonson.zettaiexplorer.ui.gallery

import com.sonson.zettaiexplorer.ui.library.SectionMenuButton
import androidx.compose.ui.unit.Dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.browser.SelectionBar
import com.sonson.zettaiexplorer.ui.browser.TagDialog
import com.sonson.zettaiexplorer.ui.browser.TwoPaneMinWidthDp
import com.sonson.zettaiexplorer.ui.browser.shareFiles
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import java.io.File
import kotlinx.coroutines.launch

/** What the Gallery's screen can ask for; a bundle so the stateless content stays previewable. */
data class GalleryActions(
    val onBack: () -> Unit = {},
    val onFilter: (GalleryFilter) -> Unit = {},
    val onLayout: (GalleryLayout) -> Unit = {},
    val onDensity: (GalleryDensity) -> Unit = {},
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
    val onMoveTo: () -> Unit = {},
    val onCopyTo: () -> Unit = {},
    /** Copies the selected pictures with the batch options chosen in the dialog; the Gallery stays open (the notification says when it ends). */
    val onProcessImages: (com.sonson.zettaiexplorer.domain.ImageBatchOptions) -> Unit = {},
    val onMoveToVault: () -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** The Gallery's timeline: every photo, GIF and video, newest first, under one header per day. */
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onOpenMedia: (String) -> Unit,
    onBack: () -> Unit,
    /** Move or copy [paths] into a folder: the explorer takes over (see [GalleryEvent.Transfer]). */
    onTransfer: (List<String>, File, ClipboardMode) -> Unit = { _, _, _ -> },
    /** Copy [paths] with the batch options: the explorer's background job runs it. */
    onProcessImages: (List<String>, com.sonson.zettaiexplorer.domain.ImageBatchOptions) -> Unit = { _, _ -> },
    onMoveToVault: (List<String>) -> Unit = {},
    /** The width the library's own panel takes beside this screen. */
    paneWidth: Dp = 0.dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val shareFailed = stringResource(R.string.share_failed)

    // The media index and the disk change while the app is away: read again every time the screen opens.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } - paneWidth >= TwoPaneMinWidthDp.dp
    val sideBySide = wide && state.view != GalleryView.Timeline
    // Back leaves the selection first, then the folder or the collection that is open (side by side, choosing in the list is not "opening").
    BackHandler(enabled = state.selecting || state.selectingFolders || (!sideBySide && (state.folder != null || state.collection != null))) {
        when {
            state.selecting -> viewModel.clearSelection()
            state.selectingFolders -> viewModel.collections.clearFolders()
            state.folder != null -> viewModel.closeFolder()
            else -> viewModel.closeCollection()
        }
    }
    if (state.confirmDelete) DeleteDialog(state.selection.size, viewModel::deleteSelection, viewModel::dismissDelete, sizeBytes = state.entries.filter { it.path in state.selection }.sumOf { it.sizeBytes })
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GalleryEvent.DeleteFailed ->
                    snackbar.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
                is GalleryEvent.AddedToCollection -> snackbar.showSnackbar(resources.getString(R.string.collections_added, event.name))
                is GalleryEvent.Transfer -> onTransfer(event.paths, event.destination, event.mode)
                GalleryEvent.AlreadyThere -> snackbar.showSnackbar(resources.getString(R.string.gallery_already_there))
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
        // The same picker serves a collection and a move or a copy: what its action and its closing do depends on which one asked.
        onPickerToggle = if (state.transfer != null) viewModel::confirmTransfer else collections::pickerToggleCurrent,
        onPickerClose = if (state.transfer != null) viewModel::cancelTransfer else collections::closePicker,
        onPickerCreateFolder = collections::pickerCreateFolder,
        onPickerCreateEdited = collections::pickerCreateEdited,
    )
    GalleryContent(
        state = state,
        snackbar = snackbar,
        collectionActions = collectionActions,
        wide = wide,
        actions = GalleryActions(
            onBack = onBack,
            onFilter = viewModel::setFilter,
            onLayout = viewModel::setLayout,
            onDensity = viewModel::setDensity,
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
            onDelete = viewModel::requestDelete,
            onMoveTo = { viewModel.requestTransfer(ClipboardMode.Cut) },
            onCopyTo = { viewModel.requestTransfer(ClipboardMode.Copy) },
            onMoveToVault = { onMoveToVault(state.selection.toList()) },
            onProcessImages = { options ->
                onProcessImages(state.entries.filter { it.path in state.selection }.map { it.path }, options)
                viewModel.clearSelection()
            },
            onRetry = viewModel::refresh,
        ),
    )
    if (state.tagging) TagDialog(state.allTags, state::tagCheck, viewModel::toggleTag, viewModel::createTag, viewModel::closeTagDialog, state.tags.values, state.selection.size, state::tagCarrying)
    GalleryDialogs(state, collectionActions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GalleryContent(
    state: GalleryState,
    snackbar: SnackbarHostState,
    actions: GalleryActions,
    collectionActions: CollectionActions = CollectionActions(),
    /** The window is wide enough for two panes in the Folders and Collections views. */
    wide: Boolean = false,
) {
    val sideBySide = wide && state.view != GalleryView.Timeline
    var batchDialog by remember { mutableStateOf(false) }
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
                    actions = { QuietButton(onClick = actions.onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else {
                val openCollection = state.openCollection
                TopAppBar(
                    title = {
                        val inside = if (sideBySide) null else state.folder?.substringAfterLast('/') ?: openCollection?.name
                        Text(inside ?: stringResource(if (state.view == GalleryView.Timeline) R.string.gallery_title else state.view.label()))
                    },
                    navigationIcon = {
                        // Something opened from a list closes with the arrow; the view itself has the panel's button.
                        val back = when {
                            sideBySide -> null
                            state.folder != null -> actions.onCloseFolder
                            openCollection != null -> collectionActions.onCloseCollection
                            else -> null
                        }
                        if (back != null) {
                            IconButton(onClick = back) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                            }
                        } else {
                            SectionMenuButton()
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
            if (state.selectingFolders && state.folderSelection.none { folder -> state.vaultPaths.any { it.startsWith("$folder/") } }) {
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp)) {
                        BarAction(Glyphs.Gallery, R.string.collections_action, MaterialTheme.colorScheme.onSurface, onClick = collectionActions.onAddToCollection)
                    }
                }
            } else if (state.selecting && state.selectionConfined) {
                // Vault files are only starred and tagged from here.
                Surface(tonalElevation = 3.dp) {
                    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp)) {
                        BarAction(if (state.selectionStarred) Icons.Default.Star else Glyphs.StarOutline, R.string.action_favourite, MaterialTheme.colorScheme.onSurface, onClick = actions.onFavourite)
                        BarAction(Glyphs.Tag, R.string.action_tags, MaterialTheme.colorScheme.onSurface, onClick = actions.onTags)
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
                    onMoveTo = actions.onMoveTo,
                    onCopyTo = actions.onCopyTo,
                    clipboardActions = false,
                    onMoveToVault = actions.onMoveToVault,
                    onProcessImages = { batchDialog = true },
                    canProcessImages = state.entries.filter { it.path in state.selection }.let { picked ->
                        picked.isNotEmpty() && picked.size == state.selection.size && picked.all { it.type == com.sonson.zettaiexplorer.domain.FileType.Image }
                    },
                )
                if (batchDialog) {
                    com.sonson.zettaiexplorer.ui.browser.ImageBatchDialog(
                        state.selection.size,
                        { options -> batchDialog = false; actions.onProcessImages(options) },
                        { batchDialog = false },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(top = inner.calculateTopPadding())) {
            ActiveFilters(state, actions)
            val foldersShown = state.view == GalleryView.Folders && state.folder == null
            val collectionsShown = state.view == GalleryView.Collections && state.collection == null
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.failed -> Message(R.string.gallery_error, Glyphs.FolderOff, R.string.action_retry, actions.onRetry)
                    sideBySide -> SideBySide(state, inner.calculateBottomPadding(), actions, collectionActions)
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

@Composable
internal fun Message(text: Int, icon: ImageVector, actionLabel: Int?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null) SecondaryButton(onClick = onAction) { Text(stringResource(actionLabel)) }
    }
}
