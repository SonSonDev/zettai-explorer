package com.sonson.zettaiexplorer.ui.cleanup

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.CleanupKind
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.LargeFileChoicesMb
import com.sonson.zettaiexplorer.domain.largeFileBytes
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

/** What the screen can ask of its view model. */
data class CleanupActions(
    val onBack: () -> Unit = {},
    val onSelectKind: (CleanupKind) -> Unit = {},
    val onLargeMb: (Int) -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
)

/** Large files, APKs and screenshots found on every volume; the user picks what goes to the trash (nothing is picked for them). */
@Composable
fun CleanupScreen(viewModel: CleanupViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalContext.current.resources
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CleanupEvent.Deleted -> snackbar.showSnackbar(resources.getQuantityString(R.plurals.cleanup_deleted, event.count, event.count))
                is CleanupEvent.DeleteFailed -> snackbar.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
            }
        }
    }
    CleanupContent(
        state,
        snackbar,
        CleanupActions(
            onBack = onBack,
            onSelectKind = viewModel::select,
            onLargeMb = viewModel::setLargeMb,
            onToggle = viewModel::toggle,
            onSelectAll = viewModel::selectAll,
            onClear = viewModel::clearSelection,
            onDelete = viewModel::requestDelete,
            onConfirmDelete = viewModel::confirmDelete,
            onDismissDelete = viewModel::dismissDelete,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CleanupContent(state: CleanupState, snackbar: SnackbarHostState, actions: CleanupActions) {
    val list = state.shown
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cleanup_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    QuietButton(onClick = actions.onSelectAll, enabled = list.entries.isNotEmpty()) {
                        Text(stringResource(R.string.cleanup_select_all))
                    }
                },
            )
        },
        bottomBar = { if (state.selected.isNotEmpty()) SelectionBar(state, actions) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            KindChips(state.kind, actions.onSelectKind)
            if (state.kind == CleanupKind.Large) SizeChips(state.largeMb, actions.onLargeMb)
            if (list.scanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.cleanup_scanning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (list.entries.isEmpty()) {
                if (!list.scanning) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.cleanup_empty), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list.entries, key = { it.path }) { entry -> EntryRow(entry, entry.path in state.selected, actions.onToggle) }
                }
            }
        }
    }
    if (state.confirm) DeleteDialog(state.selected.size, actions.onConfirmDelete, actions.onDismissDelete, sizeBytes = state.freeable)
}

@Composable
private fun KindChips(selected: CleanupKind, onSelect: (CleanupKind) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CleanupKind.entries.forEach { kind ->
            FilterChip(
                selected = kind == selected,
                onClick = { onSelect(kind) },
                label = {
                    Text(
                        stringResource(
                            when (kind) {
                                CleanupKind.Large -> R.string.cleanup_tab_large
                                CleanupKind.Apk -> R.string.cleanup_tab_apk
                                CleanupKind.Screenshots -> R.string.cleanup_tab_screenshots
                            },
                        ),
                    )
                },
            )
        }
    }
}

/** The size above which a file is large, as the system writes sizes ("100 MB"). */
@Composable
private fun SizeChips(selectedMb: Int, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.cleanup_larger_than), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LargeFileChoicesMb.forEach { mb ->
            FilterChip(
                selected = mb == selectedMb,
                onClick = { onSelect(mb) },
                label = { Text(Formatter.formatShortFileSize(context, largeFileBytes(mb))) },
            )
        }
    }
}

@Composable
private fun EntryRow(entry: FileEntry, picked: Boolean, onToggle: (String) -> Unit) {
    val context = LocalContext.current
    val date = DateUtils.formatDateTime(context, entry.modifiedMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { onToggle(entry.path) }
                .padding(start = 8.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(
                    stringResource(R.string.cleanup_row_details, Formatter.formatFileSize(context, entry.sizeBytes), date, File(entry.path).parent.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

/** How many are picked and how much space that frees; Clear on the left, the trash (in the error colour, apart) on the right. */
@Composable
private fun SelectionBar(state: CleanupState, actions: CleanupActions) {
    val context = LocalContext.current
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarAction(Glyphs.Restore, R.string.duplicates_clear, MaterialTheme.colorScheme.onSurface, onClick = actions.onClear)
            Text(
                pluralStringResource(R.plurals.cleanup_selected, state.selected.size, state.selected.size, Formatter.formatFileSize(context, state.freeable)),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            BarAction(Glyphs.Trash, R.string.action_delete, MaterialTheme.colorScheme.error, onClick = actions.onDelete)
        }
    }
}

private val previewState = CleanupState(
    lists = mapOf(
        CleanupKind.Large to CleanupList(
            listOf(
                FileEntry("/storage/emulated/0/Movies/holiday.mp4", "holiday.mp4", FileType.Video, 1_400_000_000, 1_700_000_000_000),
                FileEntry("/storage/emulated/0/Download/backup.zip", "backup.zip", FileType.Archive, 640_000_000, 1_690_000_000_000),
            ),
            scanning = false,
        ),
    ),
    selected = setOf("/storage/emulated/0/Download/backup.zip"),
)

@Preview(showBackground = true)
@Composable
private fun CleanupPreview() {
    ZettaiExplorerTheme(darkTheme = false) { CleanupContent(previewState, remember { SnackbarHostState() }, CleanupActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun CleanupDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { CleanupContent(previewState, remember { SnackbarHostState() }, CleanupActions()) }
}
