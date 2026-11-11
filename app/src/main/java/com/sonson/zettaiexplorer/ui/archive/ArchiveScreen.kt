package com.sonson.zettaiexplorer.ui.archive

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.ArchiveRow
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.ProgressBanner
import com.sonson.zettaiexplorer.ui.browser.TypeBadge
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import com.sonson.zettaiexplorer.ui.theme.styledRow
import java.text.DateFormat
import java.util.Date

/**
 * An archive opened like a read-only folder: a tap on a folder goes in, a long press (or a tap while something is picked) picks, and the bar
 * extracts the pick, or everything, into a new folder next to the archive. Back climbs one folder, then closes.
 */
@Composable
fun ArchiveScreen(name: String, viewModel: ArchiveViewModel, onBack: () -> Unit, onShowFolder: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val showFolder = stringResource(R.string.archive_show_folder)

    BackHandler { if (!viewModel.back()) onBack() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is ArchiveEvent.Finished) {
                val output = event.result.output
                val answer = snackbar.showSnackbar(
                    message = archiveMessage(context, event.result),
                    actionLabel = if (output != null) showFolder else null,
                )
                if (answer == SnackbarResult.ActionPerformed && output != null) onShowFolder(output)
            }
        }
    }
    ArchiveContent(
        name = name,
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onOpen = viewModel::open,
        onToggle = viewModel::toggleSelection,
        onClearSelection = viewModel::clearSelection,
        onSelectAll = viewModel::selectAll,
        onExtractAll = { viewModel.extract(all = true) },
        onExtractSelection = { viewModel.extract(all = false) },
        onCancel = viewModel::cancel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveContent(
    name: String,
    state: ArchiveState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit = {},
    onOpen: (ArchiveRow) -> Unit = {},
    onToggle: (String) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onExtractAll: () -> Unit = {},
    onExtractSelection: () -> Unit = {},
    onCancel: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            if (state.selecting) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size)) },
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    },
                    actions = { QuietButton(onClick = onSelectAll) { Text(stringResource(R.string.action_select_all)) } },
                )
            } else {
                TopAppBar(
                    title = { Text(name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                        }
                    },
                    actions = {
                        QuietButton(onClick = onExtractAll, enabled = !state.working && state.entryCount > 0) {
                            Text(stringResource(R.string.archive_extract_all))
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column {
                state.progress?.let { ProgressBanner(it, onCancel) }
                if (state.selecting) {
                    Surface(tonalElevation = 3.dp) {
                        Row(
                            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BarAction(Glyphs.Archive, R.string.archive_extract_selection, MaterialTheme.colorScheme.onSurface, enabled = !state.working, onClick = onExtractSelection)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.archive_loading), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
                }
                state.unreadable -> Message(R.string.archive_unreadable)
                state.entryCount == 0 -> Message(R.string.archive_empty)
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item(key = "header") {
                        Text(
                            text = if (state.dir.isEmpty()) stringResource(R.string.archive_extract_hint) else "/" + state.dir,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.rows.isEmpty()) item(key = "empty") { Message(R.string.archive_folder_empty, Modifier.padding(24.dp)) }
                    items(state.rows, key = { it.path }) { row ->
                        val selected = row.path in state.selection
                        ArchiveRowItem(
                            row = row,
                            selected = selected,
                            onClick = { if (state.selecting || !row.isDirectory) onToggle(row.path) else onOpen(row) },
                            onLongClick = { onToggle(row.path) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: Int, modifier: Modifier = Modifier.fillMaxSize().padding(24.dp)) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ArchiveRowItem(row: ArchiveRow, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val style = LocalUiStyle.current
    val context = LocalContext.current
    // A path that does not exist on disk: the badge keeps its type label instead of loading a thumbnail.
    val shown = FileEntry("archive:/${row.path}", row.name, fileTypeOf(row.name, row.isDirectory), row.sizeBytes, row.modifiedMillis)
    val date = if (row.modifiedMillis > 0) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(row.modifiedMillis)) else ""
    val details = if (row.isDirectory) date else listOf(Formatter.formatFileSize(context, row.sizeBytes), date).filter { it.isNotEmpty() }.joinToString(" · ")
    Row(
        modifier = Modifier
            .styledRow(selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TypeBadge(shown, selected)
        Column(Modifier.weight(1f)) {
            Text(
                row.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (row.isDirectory) FontWeight.Medium else null,
            )
            if (details.isNotEmpty()) {
                Text(
                    details,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val previewRows = listOf(
    ArchiveRow("photos", "photos", true, 0, 1_700_000_000_000),
    ArchiveRow("notes.md", "notes.md", false, 2_048, 1_700_000_000_000),
    ArchiveRow("report.pdf", "report.pdf", false, 4_200_000, 1_690_000_000_000),
)

@Preview(showBackground = true, heightDp = 600)
@Composable
private fun ArchivePreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        ArchiveContent("holiday.zip", ArchiveState(loading = false, rows = previewRows, entryCount = 3), SnackbarHostState())
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 600)
@Composable
private fun ArchiveSelectionDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) {
        ArchiveContent(
            "holiday.zip",
            ArchiveState(loading = false, rows = previewRows, entryCount = 3, selection = setOf("notes.md"), working = true, progress = Progress(2, 5, "report.pdf")),
            SnackbarHostState(),
        )
    }
}
