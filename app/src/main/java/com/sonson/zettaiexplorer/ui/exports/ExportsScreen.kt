package com.sonson.zettaiexplorer.ui.exports

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.video.ExportEntry
import com.sonson.zettaiexplorer.data.video.ExportKind
import com.sonson.zettaiexplorer.data.video.ExportStatus
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import java.io.File

/**
 * The exports of the video and GIF editors, newest first, with a gauge for the one being made; a tap on a finished one opens its file
 * in the viewer, and its folder icon opens the folder.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportsScreen(
    viewModel: ExportsViewModel,
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.exports_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::clearFinished, enabled = items.any { it.status.isOver }) {
                        Text(stringResource(R.string.exports_clear))
                    }
                },
            )
        },
    ) { inner ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.exports_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(inner)) {
                items(items, key = { it.id }) { item ->
                    ExportRow(item, onCancel = { viewModel.cancel(item.id) }, onOpenFile = onOpenFile, onOpenFolder = onOpenFolder)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun ExportRow(item: ExportEntry, onCancel: () -> Unit, onOpenFile: (String) -> Unit, onOpenFolder: (String) -> Unit) {
    val output = item.output
    val openable = item.status == ExportStatus.Done && output != null
    val icon: ImageVector = if (item.kind == ExportKind.Gif) Glyphs.Image else Glyphs.Video
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = openable) { output?.let(onOpenFile) }
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(File(output ?: item.source).name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(subtitle(item), style = MaterialTheme.typography.bodyMedium, color = statusColour(item.status), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.status == ExportStatus.Running) {
                val progress = item.percent / 100f
                Box(Modifier.padding(top = 6.dp).fillMaxWidth()) {
                    if (item.percent > 0) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        when {
            item.status == ExportStatus.Waiting || item.status == ExportStatus.Running ->
                IconButton(onClick = onCancel) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.exports_cancel))
                }
            openable -> IconButton(onClick = { output?.let { onOpenFolder(File(it).parent.orEmpty()) } }) {
                Icon(Glyphs.Folder, contentDescription = stringResource(R.string.exports_show_folder))
            }
            else -> Box(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun statusColour(status: ExportStatus) =
    if (status == ExportStatus.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

/** "Video · 37 %", "GIF · Saved next to the original · 5 minutes ago": the kind first, then how it stands. */
@Composable
private fun subtitle(item: ExportEntry): String {
    val kind = stringResource(if (item.kind == ExportKind.Gif) R.string.exports_kind_gif else R.string.exports_kind_video)
    val status = when (item.status) {
        ExportStatus.Waiting -> stringResource(R.string.exports_waiting)
        ExportStatus.Running ->
            if (item.percent > 0) stringResource(R.string.exports_running, item.percent) else stringResource(R.string.exports_starting)
        ExportStatus.Done -> withTime(stringResource(if (item.replaced) R.string.exports_replaced else R.string.exports_done), item.finishedAt)
        ExportStatus.Failed -> withTime(stringResource(R.string.exports_failed), item.finishedAt)
        ExportStatus.Cancelled -> withTime(stringResource(R.string.exports_cancelled), item.finishedAt)
    }
    return stringResource(R.string.exports_subtitle, kind, status)
}

@Composable
private fun withTime(text: String, finishedAt: Long?): String {
    if (finishedAt == null) return text
    val ago = DateUtils.getRelativeTimeSpanString(finishedAt, System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS).toString()
    return stringResource(R.string.exports_subtitle, text, ago)
}
