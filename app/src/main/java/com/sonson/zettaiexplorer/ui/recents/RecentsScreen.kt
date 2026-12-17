package com.sonson.zettaiexplorer.ui.recents

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.RecentDay
import com.sonson.zettaiexplorer.domain.RecentFile
import com.sonson.zettaiexplorer.domain.RecentKind
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.ui.browser.TypeBadge
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

@Composable
fun RecentsScreen(viewModel: RecentsViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecentsContent(state, onBack, onOpen, viewModel::setKind, viewModel::askClear)
    if (state.confirmClear) {
        AlertDialog(
            onDismissRequest = viewModel::dismissClear,
            title = { Text(stringResource(R.string.recents_clear_title)) },
            text = { Text(stringResource(R.string.recents_clear_body)) },
            confirmButton = { DangerButton(onClick = viewModel::clear) { Text(stringResource(R.string.recents_clear)) } },
            dismissButton = { QuietButton(onClick = viewModel::dismissClear) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RecentsContent(
    state: RecentsState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onKind: (RecentKind) -> Unit,
    onClear: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.shortcut_recents)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    QuietButton(onClick = onClear, enabled = state.total > 0) {
                        Text(stringResource(R.string.recents_clear), color = if (state.total > 0) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified)
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RecentKind.entries, key = { it.name }) { kind ->
                    FilterChip(selected = state.kind == kind, onClick = { onKind(kind) }, label = { Text(stringResource(kind.label())) })
                }
            }
            when {
                !state.loaded -> Unit
                state.groups.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(if (state.total == 0) R.string.recents_empty else R.string.recents_empty_filter),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    state.groups.forEach { (day, files) ->
                        item(key = "day-${day.name}") {
                            Text(
                                stringResource(day.label()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                            )
                        }
                        items(files, key = { it.path }) { file -> RecentRow(file, state.now, day, onOpen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(file: RecentFile, now: Long, day: RecentDay, onOpen: (String) -> Unit) {
    val name = file.path.substringAfterLast('/')
    val folder = file.path.substringBeforeLast('/').substringAfterLast('/')
    val flags = if (day == RecentDay.Today || day == RecentDay.Yesterday) DateUtils.FORMAT_SHOW_TIME else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    val moment = DateUtils.formatDateTime(androidx.compose.ui.platform.LocalContext.current, file.openedAt, flags)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onOpen(file.path) }.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TypeBadge(FileEntry(file.path, name, fileTypeOf(name, false), 0L, 0L), selected = false)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(
                "$folder \u00b7 $moment",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun RecentKind.label(): Int = when (this) {
    RecentKind.All -> R.string.recents_kind_all
    RecentKind.Images -> R.string.shortcut_images
    RecentKind.Videos -> R.string.shortcut_videos
    RecentKind.Pdf -> R.string.shortcut_pdf
    RecentKind.Comics -> R.string.shortcut_comics
    RecentKind.Documents -> R.string.recents_kind_documents
}

private fun RecentDay.label(): Int = when (this) {
    RecentDay.Today -> R.string.recents_today
    RecentDay.Yesterday -> R.string.recents_yesterday
    RecentDay.ThisWeek -> R.string.recents_this_week
    RecentDay.Earlier -> R.string.recents_earlier
}

private val previewNow = 1_800_000_000_000L
private val previewGroups = listOf(
    RecentDay.Today to listOf(RecentFile("/s/Download/volume-2.cbz", previewNow - 3_600_000), RecentFile("/s/ZTest/zoom-test.pdf", previewNow - 7_200_000)),
    RecentDay.Yesterday to listOf(RecentFile("/s/DCIM/Camera/holiday.jpg", previewNow - 100_000_000)),
)

@Preview(showBackground = true, heightDp = 560)
@Composable
private fun RecentsPreview() {
    ZettaiExplorerTheme(darkTheme = false) { RecentsContent(RecentsState(true, groups = previewGroups, total = 3, now = previewNow), {}, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 560)
@Composable
private fun RecentsDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { RecentsContent(RecentsState(true, groups = previewGroups, total = 3, now = previewNow), {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun RecentsEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) { RecentsContent(RecentsState(true), {}, {}, {}, {}) }
}
