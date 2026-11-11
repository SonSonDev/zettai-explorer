package com.sonson.zettaiexplorer.ui.duplicates

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.domain.DuplicateFile
import com.sonson.zettaiexplorer.domain.DuplicateGroup
import com.sonson.zettaiexplorer.domain.folder
import com.sonson.zettaiexplorer.ui.browser.BarAction
import com.sonson.zettaiexplorer.ui.browser.DeleteDialog
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

/** What the screen can ask of its view model. */
data class DuplicatesActions(
    val onBack: () -> Unit = {},
    val onToggle: (String) -> Unit = {},
    val onKeepOldest: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
)

/** The identical files found under a folder, grouped; the user picks the copies to send to the trash (nothing is picked for them). */
@Composable
fun DuplicatesScreen(viewModel: DuplicatesViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalContext.current.resources
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DuplicatesEvent.Deleted -> snackbar.showSnackbar(resources.getQuantityString(R.plurals.duplicates_deleted, event.count, event.count))
                is DuplicatesEvent.DeleteFailed -> snackbar.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
            }
        }
    }
    DuplicatesContent(
        state,
        snackbar,
        DuplicatesActions(
            onBack = onBack,
            onToggle = viewModel::toggle,
            onKeepOldest = viewModel::keepOldest,
            onClear = viewModel::clearSelection,
            onDelete = viewModel::requestDelete,
            onConfirmDelete = viewModel::confirmDelete,
            onDismissDelete = viewModel::dismissDelete,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DuplicatesContent(state: DuplicatesState, snackbar: SnackbarHostState, actions: DuplicatesActions) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.duplicates_title))
                        Text(
                            File(state.folder).name.ifEmpty { state.folder },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    QuietButton(onClick = actions.onKeepOldest, enabled = state.groups.isNotEmpty()) {
                        Text(stringResource(R.string.duplicates_keep_oldest))
                    }
                },
            )
        },
        bottomBar = { if (state.selected.isNotEmpty()) SelectionBar(state, actions) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (state.scanning) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    pluralStringResource(R.plurals.duplicates_scanning, state.filesSeen, state.filesSeen),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (state.groups.isEmpty()) {
                if (!state.scanning) Message(R.string.duplicates_none)
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(state.groups, key = { it.files.first().path }) { group ->
                        GroupBlock(group, state.folder, state.selected, actions.onToggle)
                    }
                }
            }
        }
    }
    if (state.confirm) DeleteDialog(state.selected.size, actions.onConfirmDelete, actions.onDismissDelete)
}

@Composable
private fun Message(text: Int) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One set of identical files: a heading with how many and how big, then a row per copy. */
@Composable
private fun GroupBlock(group: DuplicateGroup, root: String, selected: Set<String>, onToggle: (String) -> Unit) {
    val context = LocalContext.current
    Column {
        Text(
            stringResource(R.string.duplicates_group, group.files.size, Formatter.formatFileSize(context, group.sizeBytes)),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
        group.files.forEach { file -> CopyRow(file, root, file.path in selected, onToggle) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun CopyRow(file: DuplicateFile, root: String, picked: Boolean, onToggle: (String) -> Unit) {
    val date = DateUtils.formatDateTime(LocalContext.current, file.modifiedMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onToggle(file.path) }
            .padding(start = 8.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(File(file.path).name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(
                stringResource(R.string.duplicates_row_details, shownFolder(file, root), date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
    }
}

/** How many are picked and how much space that frees; Clear on the left, the trash (in the error colour, apart) on the right. */
@Composable
private fun SelectionBar(state: DuplicatesState, actions: DuplicatesActions) {
    val context = LocalContext.current
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarAction(Glyphs.Restore, R.string.duplicates_clear, MaterialTheme.colorScheme.onSurface, onClick = actions.onClear)
            Text(
                pluralStringResource(
                    R.plurals.duplicates_selected, state.selected.size, state.selected.size, Formatter.formatFileSize(context, state.freeable),
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            )
            BarAction(Glyphs.Trash, R.string.action_delete, MaterialTheme.colorScheme.error, onClick = actions.onDelete)
        }
    }
}

private val previewState = DuplicatesState(
    folder = "/storage/emulated/0/DCIM",
    scanning = false,
    filesSeen = 240,
    groups = listOf(
        DuplicateGroup(
            4_200_000,
            listOf(
                DuplicateFile("/storage/emulated/0/DCIM/IMG_0042.jpg", 1_700_000_000_000),
                DuplicateFile("/storage/emulated/0/DCIM/Backup/IMG_0042 (1).jpg", 1_700_100_000_000),
                DuplicateFile("/storage/emulated/0/DCIM/Sent/IMG_0042.jpg", 1_700_200_000_000),
            ),
        ),
        DuplicateGroup(
            900_000,
            listOf(
                DuplicateFile("/storage/emulated/0/DCIM/scan.pdf", 1_690_000_000_000),
                DuplicateFile("/storage/emulated/0/DCIM/Old/scan.pdf", 1_690_500_000_000),
            ),
        ),
    ),
    selected = setOf("/storage/emulated/0/DCIM/Backup/IMG_0042 (1).jpg"),
)

@Preview(showBackground = true)
@Composable
private fun DuplicatesPreview() {
    ZettaiExplorerTheme(darkTheme = false) { DuplicatesContent(previewState, remember { SnackbarHostState() }, DuplicatesActions()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun DuplicatesDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { DuplicatesContent(previewState, remember { SnackbarHostState() }, DuplicatesActions()) }
}

/** The folder of [file] below the folder searched ("B/sub"), or the searched folder's own name when the file lies directly in it. */
private fun shownFolder(file: DuplicateFile, root: String): String {
    val rootFile = File(root)
    val relative = File(file.folder()).relativeToOrNull(rootFile)?.path.orEmpty().replace('\\', '/')
    return relative.ifEmpty { rootFile.name }
}
