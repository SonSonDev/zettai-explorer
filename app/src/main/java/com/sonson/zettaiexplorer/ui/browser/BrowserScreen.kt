package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.ui.gallery.CopyPickerTexts
import com.sonson.zettaiexplorer.ui.shortcut.PinTarget
import com.sonson.zettaiexplorer.ui.shortcut.pinTargetOf
import com.sonson.zettaiexplorer.ui.shortcut.pinToHomeScreen
import com.sonson.zettaiexplorer.ui.gallery.MovePickerTexts
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.ui.settings.FolderPickerDialog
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.selectedBytes
import kotlinx.coroutines.launch
import java.io.File


@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    /** Back from the first view of the explorer (the root of a volume, or a view opened from the home): leaves the explorer. */
    onBack: () -> Unit,
    /** The page of a results view (a type, the Favourites): no folder tabs, no folder tree, and "Show in folder" leaves it for [onFolderShown]. */
    resultsOnly: Boolean = false,
    onFolderShown: () -> Unit = {},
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
    /** The selection holds several items: the rename page takes over. */
    onOpenBatchRename: () -> Unit,
    /** Whether a path is in the vault: nothing of it can be pinned to the home screen. */
    inVault: (String) -> Boolean = { false },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.share_failed)
    val openFailed = stringResource(R.string.open_failed)
    val pinUnsupported = stringResource(R.string.pin_unsupported)
    val scope = rememberCoroutineScope()
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.paste()
    }
    // Back leaves selection mode, then goes to the parent folder; from the root of a volume it leaves the explorer for the home page.
    BackHandler(enabled = !LocalPanelOpen.current) { if (!viewModel.up()) onBack() }
    BrowserMessages(viewModel, snackbarHost, onEditText)
    // A card or a USB drive may have been plugged in or removed while the app was away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshVolumes()
    }
    BrowserContent(
        state = state,
        canPaste = viewModel.canPaste(state),
        resultsOnly = resultsOnly,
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
            onUp = { if (!viewModel.up()) onBack() },
            onSort = viewModel::setSort,
            onToggleHidden = viewModel::toggleHidden,
            onToggleViewMode = viewModel::toggleViewMode,
            onNavigate = viewModel::open,
            onFavourite = viewModel::toggleFavourite,
            onTags = viewModel::openTagDialog,
            onToggleTag = viewModel::toggleTag,
            onCreateTag = viewModel::createTag,
            onCloseTags = viewModel::closeTagDialog,
            onOpenRules = onOpenRules,
            onOpenTidy = onOpenTidy,
            onOpenVault = onOpenVault,
            onMoveToVault = { onMoveToVault(state.selection.toList()) },
            onMoveTo = { viewModel.requestTransfer(ClipboardMode.Cut) },
            onCopyTo = { viewModel.requestTransfer(ClipboardMode.Copy) },
            onTransferConfirm = viewModel::confirmTransfer,
            onTransferCancel = viewModel::cancelTransfer,
            onPickerOpen = viewModel::pickerOpen,
            onPickerStorages = viewModel::pickerStorages,
            onPickerCreateFolder = viewModel::pickerCreateFolder,
            onPickerCreateEdited = viewModel::pickerCreateEdited,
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
            onShowFolder = {
                viewModel.showInFolder()
                if (resultsOnly) onFolderShown()
            },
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
            canPin = pinTargetOf(state, inVault) != null,
            onPin = {
                val target = pinTargetOf(state, inVault)
                if (target != null && !pinToHomeScreen(context, target)) scope.launch { snackbarHost.showSnackbar(pinUnsupported) }
            },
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

/** The shortcut that can be pinned for the one item selected, null when several are selected or the item is not one a shortcut is offered for. */
private fun pinTargetOf(state: BrowserState, inVault: (String) -> Boolean): PinTarget? {
    if (state.selection.size != 1) return null
    val entry = (state.listing as? Listing.Content)?.entries.orEmpty().firstOrNull { it.path in state.selection } ?: return null
    return pinTargetOf(entry.path, entry.type, inVault(entry.path))
}

/** Selected entries that are plain files (folders cannot be shared). */
private fun selectedFiles(state: BrowserState): List<FileEntry> =
    (state.listing as? Listing.Content)?.entries.orEmpty()
        .filter { it.path in state.selection && it.type != FileType.Folder }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserContent(
    state: BrowserState,
    actions: BrowserActions,
    canPaste: Boolean = false,
    twoPane: Boolean = false,
    resultsOnly: Boolean = false,
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit = {},
) {
    // A tablet shows the pane next to the content; a phone has the app's side panel, opened by a swipe (see PhoneDrawer).
    BrowserScaffold(state, actions, canPaste, twoPane && !resultsOnly, resultsOnly, snackbarHost, miniPlayer)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserScaffold(
    state: BrowserState,
    actions: BrowserActions,
    canPaste: Boolean,
    twoPane: Boolean,
    resultsOnly: Boolean,
    snackbarHost: SnackbarHostState,
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit,
) {
    var batchDialog by remember { mutableStateOf(false) }
    Scaffold(
        topBar = { BrowserTopBar(state, actions, resultsOnly) },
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
                        onPin = actions.onPin,
                        canPin = actions.canPin,
                        onProperties = actions.onProperties,
                        canProperties = state.selection.size == 1,
                        onEditText = actions.onEditText,
                        canEditText = state.selection.size == 1 && selectedFiles(state).size == 1,
                        onProcessImages = { batchDialog = true },
                        canProcessImages = selectedFiles(state).let { files -> files.isNotEmpty() && files.size == state.selection.size && files.all { it.type == FileType.Image } },
                        onDelete = actions.onDelete,
                        onMoveToVault = actions.onMoveToVault,
                        onMoveTo = actions.onMoveTo,
                        onCopyTo = actions.onCopyTo,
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
                if (state.hasTabs && !resultsOnly) TabStrip(state, actions.onSelectTab, actions.onCloseTab, actions.onNewTab)
                if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (!state.inTypeView && !state.favouritesView) PathBar(state.root, state.dir, state.roots, actions.onNavigate)
                state.progress?.let { ProgressBanner(it, actions.onCancelOperation) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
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
    val transferMode = state.transfer
    state.picker?.takeIf { transferMode != null }?.let { picked ->
        FolderPickerDialog(
            state = picked,
            marked = emptySet(),
            onOpen = actions.onPickerOpen,
            onToggle = actions.onTransferConfirm,
            onClose = actions.onTransferCancel,
            onStorages = actions.onPickerStorages,
            onCreateFolder = actions.onPickerCreateFolder,
            onCreateEdited = actions.onPickerCreateEdited,
            texts = if (transferMode == ClipboardMode.Cut) MovePickerTexts else CopyPickerTexts,
        )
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
