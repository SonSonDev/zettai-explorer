package com.sonson.zettaiexplorer.ui.trash

import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import androidx.compose.ui.tooling.preview.Preview
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.data.files.TrashEntry
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.TrashRetentionDays
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.TypeBadge
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.styledRow
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun TrashScreen(viewModel: TrashViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val resources = LocalResources.current

    // The trash changes elsewhere (deletes, retention): reload every time the screen opens.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    BackHandler(enabled = state.selecting) { viewModel.up() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is TrashEvent.Restored ->
                    if (event.failed == 0) {
                        resources.getQuantityString(R.plurals.trash_restored, event.restored, event.restored)
                    } else {
                        resources.getString(R.string.trash_restore_partial, event.restored, event.failed)
                    }
                is TrashEvent.DeletedForever ->
                    resources.getQuantityString(R.plurals.trash_deleted_forever, event.count, event.count)
            }
            snackbarHost.showSnackbar(message)
        }
    }

    TrashContent(
        state = state,
        snackbarHost = snackbarHost,
        onBack = onBack,
        onToggle = viewModel::toggleSelection,
        onClearSelection = viewModel::clearSelection,
        onSelectAll = viewModel::selectAll,
        onRestore = viewModel::restoreSelected,
        onDeleteForever = viewModel::requestDeleteSelected,
        onEmpty = viewModel::requestEmpty,
    )
    state.confirm?.let { confirm ->
        val count = if (confirm == TrashConfirm.EmptyAll) state.entries.orEmpty().size else state.selection.size
        ConfirmDialog(confirm, count, onConfirm = viewModel::confirm, onDismiss = viewModel::dismissConfirm)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashContent(
    state: TrashState,
    snackbarHost: SnackbarHostState,
    onBack: () -> Unit,
    onToggle: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
    onEmpty: () -> Unit,
) {
    Scaffold(
        topBar = {
            if (state.selecting) {
                TopAppBar(
                    title = {
                        Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size))
                    },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = { QuietButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.trash_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                        }
                    },
                    actions = {
                        // A bar holds quiet text actions: a framed button would overflow it. The error colour still says it is destructive.
                        QuietButton(onClick = onEmpty, enabled = !state.entries.isNullOrEmpty()) {
                            Text(stringResource(R.string.action_empty_trash), color = if (state.entries.isNullOrEmpty()) Color.Unspecified else MaterialTheme.colorScheme.error)
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = { if (state.selecting) SelectionBar(onRestore, onDeleteForever) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val entries = state.entries
            when {
                entries == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                entries.isEmpty() -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.trash_empty), style = MaterialTheme.typography.bodyLarge)
                    RetentionNote()
                }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item { RetentionNote(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    items(entries, key = { it.id }) { entry ->
                        TrashRow(entry, selected = entry.id in state.selection, onClick = { onToggle(entry.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RetentionNote(modifier: Modifier = Modifier) {
    Text(
        text = pluralStringResource(R.plurals.trash_retention_note, TrashRetentionDays, TrashRetentionDays),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** A tap selects: there is nothing to open in the trash, only to restore or delete. */
@Composable
private fun TrashRow(entry: TrashEntry, selected: Boolean, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    val context = LocalContext.current
    val shown = FileEntry(
        path = entry.storedPath,
        name = entry.name,
        type = fileTypeOf(entry.name, entry.isDirectory),
        sizeBytes = entry.sizeBytes,
        modifiedMillis = entry.trashedAtMillis,
    )
    val origin = File(entry.originalPath).parentFile?.name.orEmpty()
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.trashedAtMillis))
    Row(
        modifier = Modifier
            .styledRow(selected)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TypeBadge(shown, selected)
        Column(Modifier.weight(1f)) {
            Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.trash_row_subtitle, origin, Formatter.formatFileSize(context, entry.sizeBytes), date),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Restore on the left (frequent, harmless); the irreversible action alone on the far right. */
@Composable
private fun SelectionBar(onRestore: () -> Unit, onDeleteForever: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        // The same icon-over-label actions as the explorer's selection bar.
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarAction(Glyphs.Restore, R.string.action_restore, MaterialTheme.colorScheme.onSurface, onClick = onRestore)
            Box(Modifier.weight(1f))
            BarAction(Glyphs.Trash, R.string.action_delete_forever, MaterialTheme.colorScheme.error, onClick = onDeleteForever)
        }
    }
}

@Composable
private fun ConfirmDialog(confirm: TrashConfirm, count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val title = when (confirm) {
        TrashConfirm.EmptyAll -> pluralStringResource(R.plurals.trash_empty_confirm_title, count, count)
        TrashConfirm.DeleteSelected -> pluralStringResource(R.plurals.trash_delete_confirm_title, count, count)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(stringResource(R.string.trash_irreversible)) },
        confirmButton = {
            DangerButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete_forever)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private val previewEntries = listOf(
    TrashEntry("1", "holiday.zip", "/storage/emulated/0/Download/holiday.zip", "/trash/1", 1_700_000_000_000, 48_000_000, false),
    TrashEntry("2", "scans", "/storage/emulated/0/Documents/scans", "/trash/2", 1_690_000_000_000, 3_200_000, true),
    TrashEntry("3", "notes.txt", "/storage/emulated/0/Documents/notes.txt", "/trash/3", 1_680_000_000_000, 2_048, false),
)

@Composable
private fun TrashPreviewContent(state: TrashState) =
    TrashContent(state, SnackbarHostState(), onBack = {}, onToggle = {}, onClearSelection = {}, onSelectAll = {}, onRestore = {}, onDeleteForever = {}, onEmpty = {})

@Preview(showBackground = true, heightDp = 600)
@Composable
private fun TrashPreview() {
    ZettaiExplorerTheme(darkTheme = false) { TrashPreviewContent(TrashState(entries = previewEntries)) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 600)
@Composable
private fun TrashSelectionDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { TrashPreviewContent(TrashState(entries = previewEntries, selection = setOf("2"))) }
}

@Preview(showBackground = true, heightDp = 400)
@Composable
private fun TrashEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) { TrashPreviewContent(TrashState(entries = emptyList())) }
}

