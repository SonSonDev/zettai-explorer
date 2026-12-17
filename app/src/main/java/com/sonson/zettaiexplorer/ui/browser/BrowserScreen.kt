package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.ui.theme.glyph
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.ui.archive.archiveMessage
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.selectedBytes
import kotlinx.coroutines.launch
import java.io.File

/** Everything the explorer UI can ask for, so previews and tests can pass no-ops. */
data class BrowserActions(
    val onOpen: (FileEntry) -> Unit = {},
    val onUp: () -> Unit = {},
    val onSort: (SortOrder) -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    val onToggleViewMode: () -> Unit = {},
    val onNavigate: (File) -> Unit = {},
    val onOpenType: (TypeFilter) -> Unit = {},
    val onOpenFavourites: () -> Unit = {},
    val onOpenGallery: () -> Unit = {},
    val onOpenMusic: () -> Unit = {},
    val onOpenComicLibrary: () -> Unit = {},
    /** Shows the home page. */
    val onGoHome: () -> Unit = {},
    /** Opens an entry of the home page (also asked by the drawer and the tablet pane). */
    val onOpenEntry: (HomeEntry) -> Unit = {},
    val onFavourite: () -> Unit = {},
    val onTags: () -> Unit = {},
    val onToggleTag: (String) -> Unit = {},
    val onCreateTag: (String) -> Unit = {},
    val onCloseTags: () -> Unit = {},
    val onToggleTree: (String) -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onQueryChange: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onToggleSelect: (String) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onCut: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onShowFolder: () -> Unit = {},
    val onRevealed: () -> Unit = {},
    val onRenameText: (String) -> Unit = {},
    val onConfirmRename: () -> Unit = {},
    val onDismissRename: () -> Unit = {},
    val onGoToPath: () -> Unit = {},
    val onNewTab: () -> Unit = {},
    val onSelectTab: (Int) -> Unit = {},
    val onCloseTab: (Int) -> Unit = {},
    val onGoToPathText: (String) -> Unit = {},
    val onConfirmGoToPath: () -> Unit = {},
    val onDismissGoToPath: () -> Unit = {},
    val onCopyPath: () -> Unit = {},
    val onProperties: () -> Unit = {},
    val onDismissProperties: () -> Unit = {},
    val onNewFolder: () -> Unit = {},
    val onNewFile: () -> Unit = {},
    val onEditText: () -> Unit = {},
    val onNewFolderText: (String) -> Unit = {},
    val onConfirmNewFolder: () -> Unit = {},
    val onDismissNewFolder: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onPaste: () -> Unit = {},
    val onCancelPaste: () -> Unit = {},
    val onCancelOperation: () -> Unit = {},
    val onZip: () -> Unit = {},
    /** Copies the selected pictures with the batch options chosen in the dialog (see [ImageBatchDialog]). */
    val onProcessImages: (com.sonson.zettaiexplorer.domain.ImageBatchOptions) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onResolveConflict: (ConflictDecision) -> Unit = {},
    val onOpenTrash: () -> Unit = {},
    val onOpenRules: () -> Unit = {},
    val onOpenTidy: () -> Unit = {},
    val onOpenVault: () -> Unit = {},
    val onMoveToVault: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenExports: () -> Unit = {},
    val onOpenDuplicates: () -> Unit = {},
    val onOpenCleanup: () -> Unit = {},
    val onOpenTerminal: () -> Unit = {},
    val onOpenFtp: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSaveRule: () -> Unit = {},
    val onRuleName: (String) -> Unit = {},
    val onRuleDestination: (String) -> Unit = {},
    val onConfirmRule: () -> Unit = {},
    val onDismissRule: () -> Unit = {},
)

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    onOpenMedia: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    onOpenComic: (String) -> Unit,
    onOpenText: (String) -> Unit,
    /** Opens the text editor on a file whatever its extension (a new empty file, or "Edit as text"). */
    onEditText: (String) -> Unit,
    onOpenHtml: (String) -> Unit,
    onOpenArchive: (String) -> Unit,
    onOpenAudio: (String) -> Unit,
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenRecents: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenTidy: () -> Unit,
    onOpenVault: () -> Unit,
    onMoveToVault: (List<String>) -> Unit,
    onOpenExports: () -> Unit,
    onOpenDuplicates: (String) -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenTerminal: (String) -> Unit,
    onOpenFtp: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenComicLibrary: () -> Unit,
    /** The selection holds several items: the rename page takes over. */
    onOpenBatchRename: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.share_failed)
    val openFailed = stringResource(R.string.open_failed)
    val scope = rememberCoroutineScope()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.paste()
    }
    // Back leaves selection mode, then goes to the parent folder, then to the home page; on the home the system handles it.
    BackHandler(enabled = !state.home || state.hasTabs) { viewModel.up() }
    BrowserMessages(viewModel, snackbarHost, onEditText)
    // A card or a USB drive may have been plugged in or removed while the app was away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshVolumes()
        viewModel.refreshHome()
    }
    BrowserContent(
        state = state,
        canPaste = viewModel.canPaste(state),
        twoPane = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= TwoPaneMinWidthDp.dp,
        snackbarHost = snackbarHost,
        miniPlayer = miniPlayer,
        actions = BrowserActions(
            onOpen = { entry ->
                when (if (entry.missing) null else entry.type) {
                    null -> viewModel.reportMissing(entry.path)
                    FileType.Folder -> viewModel.open(File(entry.path))
                    FileType.Image, FileType.Gif, FileType.Video -> onOpenMedia(entry.path)
                    FileType.Pdf -> onOpenPdf(entry.path)
                    FileType.Comic -> onOpenComic(entry.path)
                    FileType.Text -> onOpenText(entry.path)
                    FileType.Html, FileType.Markdown -> onOpenHtml(entry.path)
                    FileType.Archive -> onOpenArchive(entry.path)
                    FileType.Audio -> onOpenAudio(entry.path)
                    FileType.Apk, FileType.Other ->
                        if (!openWithExternalApp(context, File(entry.path))) {
                            scope.launch { snackbarHost.showSnackbar(openFailed) }
                        }
                }
            },
            onUp = { viewModel.up() },
            onSort = viewModel::setSort,
            onToggleHidden = viewModel::toggleHidden,
            onToggleViewMode = viewModel::toggleViewMode,
            onNavigate = viewModel::open,
            onOpenType = viewModel::openType,
            onOpenFavourites = viewModel::openFavourites,
            onOpenGallery = onOpenGallery,
            onOpenMusic = onOpenMusic,
            onOpenComicLibrary = onOpenComicLibrary,
            onGoHome = viewModel::goHome,
            onOpenEntry = { entry ->
                when (entry) {
                    HomeEntry.Gallery -> onOpenGallery()
                    HomeEntry.Music -> onOpenMusic()
                    HomeEntry.Comics -> onOpenComicLibrary()
                    HomeEntry.Favourites -> viewModel.openFavourites()
                    HomeEntry.Downloads -> viewModel.open(File(state.primaryDir, "Download"))
                    HomeEntry.Trash -> onOpenTrash()
                    HomeEntry.Recents -> onOpenRecents()
                    HomeEntry.Tags -> onOpenTags()
                    else -> entry.typeFilter?.let(viewModel::openType)
                }
            },
            onFavourite = viewModel::toggleFavourite,
            onTags = viewModel::openTagDialog,
            onToggleTag = viewModel::toggleTag,
            onCreateTag = viewModel::createTag,
            onCloseTags = viewModel::closeTagDialog,
            onOpenRules = onOpenRules,
            onOpenTidy = onOpenTidy,
            onOpenVault = onOpenVault,
            onMoveToVault = { onMoveToVault(state.selection.toList()) },
            onRefresh = viewModel::refresh,
            onOpenExports = onOpenExports,
            onOpenDuplicates = { onOpenDuplicates(state.dir.path) },
            onOpenCleanup = onOpenCleanup,
            onOpenTerminal = { onOpenTerminal(state.dir.path) },
            onOpenFtp = onOpenFtp,
            onOpenSettings = onOpenSettings,
            onSaveRule = viewModel::openRuleDialog,
            onRuleName = viewModel::setRuleName,
            onRuleDestination = viewModel::setRuleDestination,
            onConfirmRule = viewModel::confirmRule,
            onDismissRule = viewModel::dismissRule,
            onToggleTree = viewModel::toggleTreeNode,
            onOpenSearch = viewModel::openSearch,
            onQueryChange = viewModel::setQuery,
            onRetry = viewModel::refresh,
            onToggleSelect = viewModel::toggleSelection,
            onClearSelection = viewModel::clearSelection,
            onSelectAll = viewModel::selectAll,
            onCut = viewModel::cut,
            onCopy = viewModel::copy,
            onRename = { if (state.selection.size > 1) onOpenBatchRename() else viewModel.requestRename() },
            onShowFolder = viewModel::showInFolder,
            onRevealed = viewModel::revealed,
            onRenameText = viewModel::setRenameText,
            onConfirmRename = viewModel::confirmRename,
            onDismissRename = viewModel::dismissRename,
            onGoToPath = viewModel::requestGoToPath,
            onNewTab = viewModel::newTab,
            onSelectTab = viewModel::selectTab,
            onCloseTab = viewModel::closeTab,
            onGoToPathText = viewModel::setGoToPathText,
            onConfirmGoToPath = viewModel::confirmGoToPath,
            onDismissGoToPath = viewModel::dismissGoToPath,
            onCopyPath = { copyToClipboard(context, state.selectedPathsInListOrder.joinToString("\n")) },
            onProperties = viewModel::requestProperties,
            onDismissProperties = viewModel::dismissProperties,
            onNewFolder = viewModel::requestNewFolder,
            onNewFile = viewModel::requestNewFile,
            onEditText = { selectedFiles(state).singleOrNull()?.let { onEditText(it.path) } },
            onNewFolderText = viewModel::setNewFolderText,
            onConfirmNewFolder = viewModel::confirmNewFolder,
            onDismissNewFolder = viewModel::dismissNewFolder,
            onShare = {
                val files = selectedFiles(state).map { File(it.path) }
                if (!shareFiles(context, files)) {
                    scope.launch { snackbarHost.showSnackbar(shareFailed) }
                }
            },
            onDelete = viewModel::requestDelete,
            // The progress notification needs the notification permission; ask first, paste either way.
            onPaste = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    viewModel.paste()
                } else {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onCancelPaste = viewModel::cancelClipboard,
            onCancelOperation = viewModel::cancelOperation,
            onZip = viewModel::zip,
            onProcessImages = { options -> viewModel.processImages(options) },
            onConfirmDelete = viewModel::deleteSelection,
            onDismissDelete = viewModel::dismissDelete,
            onResolveConflict = viewModel::resolveConflict,
            onOpenTrash = onOpenTrash,
        ),
    )
}

private fun selectedBytes(state: BrowserState): Long? =
    selectedBytes((state.listing as? Listing.Content)?.entries.orEmpty(), state.selection)

/** Selected entries that are plain files (folders cannot be shared). */
private fun selectedFiles(state: BrowserState): List<FileEntry> =
    (state.listing as? Listing.Content)?.entries.orEmpty()
        .filter { it.path in state.selection && it.type != FileType.Folder }

/** Turns one-shot events into snackbars. */
@Composable
private fun BrowserMessages(viewModel: BrowserViewModel, host: SnackbarHostState, onEditText: (String) -> Unit) {
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.DeleteFailed ->
                    host.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
                is BrowserEvent.PasteCancelled ->
                    host.showSnackbar(resources.getString(R.string.paste_cancelled, event.done, event.total))
                BrowserEvent.RenameFailed -> host.showSnackbar(resources.getString(R.string.rename_failed))
                BrowserEvent.NewFolderFailed -> host.showSnackbar(resources.getString(R.string.new_folder_failed))
                is BrowserEvent.NewFileCreated -> onEditText(event.path)
                is BrowserEvent.RuleSaved -> host.showSnackbar(resources.getString(R.string.rule_saved, event.name))
                is BrowserEvent.DestinationUnavailable ->
                    host.showSnackbar(resources.getString(R.string.rule_destination_failed, event.path))
                is BrowserEvent.FavouriteMissing -> {
                    val result = host.showSnackbar(
                        message = resources.getString(R.string.favourite_missing_message),
                        actionLabel = resources.getString(R.string.favourite_remove),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.removeFavourite(event.path)
                }
                is BrowserEvent.ArchiveFinished -> host.showSnackbar(archiveMessage(context, event.result))
                is BrowserEvent.Pasted -> {
                    val r = event.result
                    val message = if (r.failures.isEmpty()) {
                        resources.getString(R.string.paste_done, r.done, r.skipped)
                    } else {
                        resources.getString(R.string.paste_failed, r.done, r.skipped, r.failures.size)
                    }
                    host.showSnackbar(message)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserContent(
    state: BrowserState,
    actions: BrowserActions,
    canPaste: Boolean = false,
    twoPane: Boolean = false,
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit = {},
) {
    // A tablet shows the pane next to the content; a phone has the app's side panel, opened by a swipe (see PhoneDrawer).
    BrowserScaffold(state, actions, canPaste, twoPane, snackbarHost, miniPlayer)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserScaffold(
    state: BrowserState,
    actions: BrowserActions,
    canPaste: Boolean,
    twoPane: Boolean,
    snackbarHost: SnackbarHostState,
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit,
) {
    var batchDialog by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { BrowserTopBar(state, actions) },
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            Column {
                val clipboard = state.clipboard
                // The selection and paste bars keep clear of the system bar themselves; the mini-player does it only when it is last.
                miniPlayer(!state.selecting && clipboard == null)
                when {
                    state.selecting -> SelectionBar(
                        canRename = true,
                        canShare = selectedFiles(state).let { it.isNotEmpty() && it.size == state.selection.size },
                        starred = state.selectionStarred,
                        onFavourite = actions.onFavourite,
                        onTags = actions.onTags,
                        onCut = actions.onCut,
                        onCopy = actions.onCopy,
                        onRename = actions.onRename,
                        onShowFolder = if (state.inResults) actions.onShowFolder else null,
                        onZip = if (state.inResults) null else actions.onZip,
                        canShowFolder = state.selection.size == 1,
                        onShare = actions.onShare,
                        onCopyPath = actions.onCopyPath,
                        onProperties = actions.onProperties,
                        canProperties = state.selection.size == 1,
                        onEditText = actions.onEditText,
                        canEditText = state.selection.size == 1 && selectedFiles(state).size == 1,
                        onProcessImages = { batchDialog = true },
                        canProcessImages = selectedFiles(state).let { files -> files.isNotEmpty() && files.size == state.selection.size && files.all { it.type == FileType.Image } },
                        onDelete = actions.onDelete,
                        onMoveToVault = actions.onMoveToVault,
                    )
                    clipboard != null -> PasteBar(
                        mode = clipboard.mode,
                        count = clipboard.paths.size,
                        canPaste = canPaste,
                        busy = state.progress != null,
                        onPaste = actions.onPaste,
                        onCancel = actions.onCancelPaste,
                    )
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (twoPane) {
                FolderTreePane(state, actions, Modifier.width(280.dp).fillMaxHeight())
                VerticalDivider()
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                if (state.hasTabs) TabStrip(state, actions.onSelectTab, actions.onCloseTab, actions.onNewTab)
                if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!state.home && !state.inTypeView && !state.favouritesView) PathBar(state.root, state.dir, state.roots, actions.onNavigate)
                state.progress?.let { ProgressBanner(it, actions.onCancelOperation) }
                if (state.home) HomeContent(state, actions, Modifier.weight(1f).fillMaxWidth()) else Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (val listing = state.listing) {
                        Listing.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        Listing.Empty -> Message(
                            stringResource(
                                when {
                                    state.searchActive -> R.string.empty_search
                                    state.favouritesView -> R.string.empty_favourites
                                    state.inTypeView -> R.string.empty_type
                                    else -> R.string.empty_folder
                                },
                            ),
                            null,
                            actions.onRetry,
                            icon = when {
                                state.searchActive -> Glyphs.Search
                                state.favouritesView -> Glyphs.StarOutline
                                state.typeFilter != null -> state.typeFilter.fileType().glyph()
                                else -> Glyphs.Folder
                            },
                        )
                        Listing.NotADirectory -> Message(
                            stringResource(R.string.error_not_folder),
                            stringResource(R.string.action_retry),
                            actions.onRetry,
                            icon = Glyphs.FolderOff,
                        )
                        Listing.Unreadable -> Message(
                            stringResource(R.string.error_unreadable),
                            stringResource(R.string.action_retry),
                            actions.onRetry,
                            icon = Glyphs.FolderOff,
                        )
                        is Listing.Content -> when (state.viewMode) {
                            ViewMode.List -> FileList(listing.entries, state.selection, actions, showFolder = state.inResults, tags = state.tags, favourites = state.favourites, reveal = state.reveal, onRevealed = actions.onRevealed)
                            ViewMode.Grid -> FileGrid(listing.entries, state.selection, actions, tags = state.tags, favourites = state.favourites, reveal = state.reveal, onRevealed = actions.onRevealed)
                        }
                    }
                }
            }
        }
    }
    if (batchDialog && state.selecting) {
        ImageBatchDialog(state.selection.size, { options -> batchDialog = false; actions.onProcessImages(options) }, { batchDialog = false })
    }
    state.ruleDraft?.let { RuleDialog(it, actions.onRuleName, actions.onRuleDestination, actions.onConfirmRule, actions.onDismissRule) }
    if (state.tagging) TagDialog(state.allTags, state::tagCheck, actions.onToggleTag, actions.onCreateTag, actions.onCloseTags, state.tags.values, state.selection.size, state::tagCarrying)
    state.conflict?.let { ConflictDialog(it, actions.onResolveConflict) }
    state.rename?.let { RenameDialog(it, actions.onRenameText, actions.onConfirmRename, actions.onDismissRename) }
    state.properties?.let { PropertiesDialog(it, actions.onDismissProperties) }
    state.goTo?.let { GoToPathDialog(it, actions.onGoToPathText, actions.onConfirmGoToPath, actions.onDismissGoToPath) }
    state.newFolder?.let { NewFolderDialog(it, actions.onNewFolderText, actions.onConfirmNewFolder, actions.onDismissNewFolder) }
    if (state.confirmDelete) {
        DeleteDialog(state.selection.size, actions.onConfirmDelete, actions.onDismissDelete, sizeBytes = selectedBytes(state))
    }
}

@Composable
private fun Message(text: String, actionLabel: String?, onAction: () -> Unit, icon: ImageVector? = null) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null) SecondaryButton(onClick = onAction) { Text(actionLabel) }
    }
}
