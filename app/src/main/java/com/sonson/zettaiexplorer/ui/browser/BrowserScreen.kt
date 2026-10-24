package com.sonson.zettaiexplorer.ui.browser

import android.text.format.Formatter
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Everything the explorer UI can ask for, so previews and tests can pass no-ops. */
data class BrowserActions(
    val onOpen: (FileEntry) -> Unit = {},
    val onUp: () -> Unit = {},
    val onSort: (SortOrder) -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    val onToggleViewMode: () -> Unit = {},
    val onNavigate: (File) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onToggleSelect: (String) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onCut: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onRenameText: (String) -> Unit = {},
    val onConfirmRename: () -> Unit = {},
    val onDismissRename: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onPaste: () -> Unit = {},
    val onCancelPaste: () -> Unit = {},
    val onCancelOperation: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onResolveConflict: (ConflictDecision) -> Unit = {},
    val onOpenTrash: () -> Unit = {},
)

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    onOpenImage: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    onOpenTrash: () -> Unit,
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
    // Back leaves selection mode, then goes to the parent folder; at the root the system handles it.
    BackHandler(enabled = state.selecting || !state.atRoot) { viewModel.up() }
    BrowserMessages(viewModel, snackbarHost)
    BrowserContent(
        state = state,
        canPaste = viewModel.canPaste(state),
        snackbarHost = snackbarHost,
        actions = BrowserActions(
            onOpen = { entry ->
                when (entry.type) {
                    FileType.Folder -> viewModel.open(File(entry.path))
                    FileType.Image, FileType.Gif -> onOpenImage(entry.path)
                    FileType.Video -> onOpenVideo(entry.path)
                    FileType.Pdf -> onOpenPdf(entry.path)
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
            onRetry = viewModel::refresh,
            onToggleSelect = viewModel::toggleSelection,
            onClearSelection = viewModel::clearSelection,
            onSelectAll = viewModel::selectAll,
            onCut = viewModel::cut,
            onCopy = viewModel::copy,
            onRename = viewModel::requestRename,
            onRenameText = viewModel::setRenameText,
            onConfirmRename = viewModel::confirmRename,
            onDismissRename = viewModel::dismissRename,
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
            onConfirmDelete = viewModel::deleteSelection,
            onDismissDelete = viewModel::dismissDelete,
            onResolveConflict = viewModel::resolveConflict,
            onOpenTrash = onOpenTrash,
        ),
    )
}

/** Selected entries that are plain files (folders cannot be shared). */
private fun selectedFiles(state: BrowserState): List<FileEntry> =
    (state.listing as? Listing.Content)?.entries.orEmpty()
        .filter { it.path in state.selection && it.type != FileType.Folder }

/** Turns one-shot events into snackbars; a delete offers an undo. */
@Composable
private fun BrowserMessages(viewModel: BrowserViewModel, host: SnackbarHostState) {
    val resources = LocalContext.current.resources
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.Deleted -> {
                    val result = host.showSnackbar(
                        message = resources.getQuantityString(R.plurals.deleted_to_trash, event.count, event.count),
                        actionLabel = resources.getString(R.string.action_undo),
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.items)
                }
                is BrowserEvent.DeleteFailed ->
                    host.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
                is BrowserEvent.PasteCancelled ->
                    host.showSnackbar(resources.getString(R.string.paste_cancelled, event.done, event.total))
                BrowserEvent.RenameFailed -> host.showSnackbar(resources.getString(R.string.rename_failed))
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
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { BrowserTopBar(state, actions) },
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            val clipboard = state.clipboard
            when {
                state.selecting -> SelectionBar(
                    canRename = state.selection.size == 1,
                    canShare = selectedFiles(state).let { it.isNotEmpty() && it.size == state.selection.size },
                    onCut = actions.onCut,
                    onCopy = actions.onCopy,
                    onRename = actions.onRename,
                    onShare = actions.onShare,
                    onDelete = actions.onDelete,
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
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PathBar(state.root, state.dir, actions.onNavigate)
            state.progress?.let { ProgressBanner(it, actions.onCancelOperation) }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (val listing = state.listing) {
                    Listing.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    Listing.Empty -> Message(stringResource(R.string.empty_folder), null, actions.onRetry)
                    Listing.NotADirectory -> Message(
                        stringResource(R.string.error_not_folder),
                        stringResource(R.string.action_retry),
                        actions.onRetry,
                    )
                    Listing.Unreadable -> Message(
                        stringResource(R.string.error_unreadable),
                        stringResource(R.string.action_retry),
                        actions.onRetry,
                    )
                    is Listing.Content -> when (state.viewMode) {
                        ViewMode.List -> FileList(listing.entries, state.selection, actions)
                        ViewMode.Grid -> FileGrid(listing.entries, state.selection, actions)
                    }
                }
            }
        }
    }
    state.conflict?.let { ConflictDialog(it.name, actions.onResolveConflict) }
    state.rename?.let { RenameDialog(it, actions.onRenameText, actions.onConfirmRename, actions.onDismissRename) }
    if (state.confirmDelete) {
        DeleteDialog(state.selection.size, actions.onConfirmDelete, actions.onDismissDelete)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTopBar(state: BrowserState, actions: BrowserActions) {
    if (state.selecting) {
        TopAppBar(
            title = {
                Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size))
            },
            navigationIcon = {
                IconButton(onClick = actions.onClearSelection) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                }
            },
            actions = {
                TextButton(onClick = actions.onSelectAll) { Text(stringResource(R.string.action_select_all)) }
            },
        )
        return
    }
    TopAppBar(
        title = {
            Text(
                text = if (state.atRoot) stringResource(R.string.storage_root) else state.dir.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            if (!state.atRoot) {
                IconButton(onClick = actions.onUp) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_up),
                    )
                }
            }
        },
        actions = {
            OptionsMenu(state, actions.onSort, actions.onToggleHidden, actions.onToggleViewMode, actions.onOpenTrash)
        },
    )
}

@Composable
private fun OptionsMenu(
    state: BrowserState,
    onSort: (SortOrder) -> Unit,
    onToggleHidden: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenTrash: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        SortKey.entries.forEach { key ->
            DropdownMenuItem(
                text = { Text(stringResource(key.label())) },
                leadingIcon = {
                    RadioButton(selected = state.sort.key == key, onClick = null)
                },
                onClick = {
                    // Choosing the active key again flips the direction.
                    val descending = state.sort.key == key && !state.sort.descending
                    onSort(SortOrder(key, descending))
                    expanded = false
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.show_hidden)) },
            trailingIcon = { Switch(checked = state.showHidden, onCheckedChange = null) },
            onClick = {
                onToggleHidden()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.view_grid)) },
            trailingIcon = { Switch(checked = state.viewMode == ViewMode.Grid, onCheckedChange = null) },
            onClick = {
                onToggleViewMode()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.trash_title)) },
            onClick = {
                onOpenTrash()
                expanded = false
            },
        )
    }
}

private fun SortKey.label(): Int = when (this) {
    SortKey.Name -> R.string.sort_name
    SortKey.Modified -> R.string.sort_modified
    SortKey.Size -> R.string.sort_size
    SortKey.Type -> R.string.sort_type
}

@Composable
private fun Message(text: String, actionLabel: String?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}
