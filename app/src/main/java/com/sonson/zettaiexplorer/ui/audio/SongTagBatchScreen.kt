package com.sonson.zettaiexplorer.ui.audio

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.data.audio.BatchFailure
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.domain.BatchField
import com.sonson.zettaiexplorer.domain.BatchForm
import com.sonson.zettaiexplorer.domain.BatchStart
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

/**
 * Stateful side. [onClose] is told the songs that now hold new tags (by path), once the user closes the report; Back while writing asks the
 * batch to stop after the song in hand, and Back with typed changes asks first.
 */
@Composable
fun SongTagBatchScreen(viewModel: SongTagBatchViewModel, onClose: (saved: Map<String, SongTags>) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askDiscard by remember { mutableStateOf(false) }
    val dirty = (state as? SongTagBatchState.Editing)?.changed == true
    val running = state is SongTagBatchState.Running
    val done = state as? SongTagBatchState.Done
    val leave = {
        when {
            running -> viewModel.stop()
            done != null -> onClose(done.saved)
            dirty -> askDiscard = true
            else -> onBack()
        }
    }
    BackHandler(enabled = running || dirty || done != null) { leave() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { picked ->
        picked?.let { viewModel.pickCover(it.toString()) }
    }
    SongTagBatchContent(
        state,
        onEdit = viewModel::edit,
        onApply = viewModel::apply,
        onStop = viewModel::stop,
        onBack = leave,
        onClose = { done?.let { onClose(it.saved) } },
        onPickCover = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemoveCover = viewModel::removeCover,
    )
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.songtags_discard_body)) },
            confirmButton = { DangerButton(onClick = onBack) { Text(stringResource(R.string.editor_discard_confirm)) } },
            dismissButton = { QuietButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_discard_keep)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongTagBatchContent(
    state: SongTagBatchState,
    onEdit: (BatchForm) -> Unit = {},
    onApply: () -> Unit = {},
    onStop: () -> Unit = {},
    onBack: () -> Unit = {},
    onClose: () -> Unit = {},
    onPickCover: () -> Unit = {},
    onRemoveCover: () -> Unit = {},
) {
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    val count = (state as? SongTagBatchState.Editing)?.count
                    Text(
                        if (count != null) stringResource(R.string.songtags_batch_title, count) else stringResource(R.string.songtags_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = state !is SongTagBatchState.Running) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
        bottomBar = {
            when (state) {
                is SongTagBatchState.Editing -> BottomBar {
                    PrimaryButton(onClick = onApply, enabled = state.changed && !state.preparingCover, modifier = Modifier.widthIn(max = FormWidth).fillMaxWidth()) {
                        Text(stringResource(R.string.songtags_batch_apply, state.count))
                    }
                }
                is SongTagBatchState.Done -> BottomBar {
                    PrimaryButton(onClick = onClose, modifier = Modifier.widthIn(max = FormWidth).fillMaxWidth()) { Text(stringResource(R.string.songtags_batch_close)) }
                }
                is SongTagBatchState.Running -> BottomBar {
                    SecondaryButton(onClick = onStop, enabled = !state.stopping, modifier = Modifier.widthIn(max = FormWidth).fillMaxWidth()) {
                        Text(stringResource(if (state.stopping) R.string.songtags_batch_stopping else R.string.songtags_batch_stop))
                    }
                }
                else -> Unit
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (state) {
                is SongTagBatchState.Loading -> Progress(stringResource(R.string.songtags_batch_loading, state.done, state.total), state.done, state.total, "")
                SongTagBatchState.NoSongs -> Message(stringResource(R.string.songtags_batch_none))
                is SongTagBatchState.Editing -> BatchFormBody(state, onEdit, onApply, onPickCover, onRemoveCover)
                is SongTagBatchState.Running -> Progress(stringResource(R.string.songtags_batch_running, state.done, state.total), state.done, state.total, state.current)
                is SongTagBatchState.Done -> Report(state)
            }
        }
    }
}

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}

@Composable
private fun BatchFormBody(
    state: SongTagBatchState.Editing,
    onEdit: (BatchForm) -> Unit,
    onApply: () -> Unit,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
) {
    val form = state.form
    val focus = LocalFocusManager.current
    val next = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
    fun mixed(field: BatchField, text: String) = if (field in state.start.mixed && text.isEmpty()) R.string.songtags_batch_mixed else null
    Column(
        Modifier.widthIn(max = FormWidth).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverRow(
            cover = state.cover,
            mixed = state.coverMixed,
            unreadable = state.coverUnreadable,
            busy = state.preparingCover,
            preparing = state.preparingCover,
            onPick = onPickCover,
            onRemove = onRemoveCover,
        )
        TextField(R.string.songtags_field_album, form.album, { onEdit(form.copy(album = it)) }, ImeAction.Next, next, supporting = mixed(BatchField.Album, form.album))
        TextField(
            R.string.songtags_field_album_artist, form.albumArtist, { onEdit(form.copy(albumArtist = it)) }, ImeAction.Next, next,
            supporting = mixed(BatchField.AlbumArtist, form.albumArtist),
        )
        TextField(
            R.string.songtags_field_year, form.year, { onEdit(form.copy(year = it)) }, ImeAction.Next, next,
            number = true, invalid = BatchField.Year in state.invalid, supporting = mixed(BatchField.Year, form.year),
        )
        TextField(
            R.string.songtags_field_genre, form.genre, { onEdit(form.copy(genre = it)) }, ImeAction.Done,
            KeyboardActions(onDone = { focus.clearFocus(); onApply() }), supporting = mixed(BatchField.Genre, form.genre),
        )
        Text(stringResource(R.string.songtags_batch_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.songtags_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (state.unreadable > 0) {
            Text(stringResource(R.string.songtags_batch_skipped, state.unreadable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun Progress(label: String, done: Int, total: Int, current: String) {
    Column(Modifier.widthIn(max = FormWidth).fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (total > 0) LinearProgressIndicator(progress = { done.toFloat() / total }, modifier = Modifier.fillMaxWidth()) else CircularProgressIndicator()
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp), textAlign = TextAlign.Center)
        if (current.isNotEmpty()) {
            Text(current, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun Message(text: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Glyphs.Audio, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 16.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** How the batch ended: how many songs changed, and which were left as they were with the reason, one line each. */
@Composable
private fun Report(state: SongTagBatchState.Done) {
    Column(
        Modifier.widthIn(max = FormWidth).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(pluralStringResource(R.plurals.songtags_batch_saved, state.saved.size, state.saved.size), style = MaterialTheme.typography.titleLarge)
        if (state.stopped) {
            Text(stringResource(R.string.songtags_batch_stopped, state.notReached), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.failures.isNotEmpty()) {
            Text(stringResource(R.string.songtags_batch_failed), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            state.failures.forEach { failure ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(File(failure.path).name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(stringResource(failure.reason.shortMessage()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun SongTagFailure.shortMessage(): Int = when (this) {
    SongTagFailure.Unsupported -> R.string.songtags_unsupported
    SongTagFailure.Unreadable -> R.string.songtags_unreadable
    SongTagFailure.Missing -> R.string.songtags_missing
    SongTagFailure.CouldNotWrite -> R.string.songtags_fail_write
    SongTagFailure.NotVerified -> R.string.songtags_fail_verify
    SongTagFailure.CouldNotTrash -> R.string.songtags_fail_trash
}

private val previewStart = BatchStart(BatchForm(albumArtist = "Collectif", year = "2001"), setOf(BatchField.Album, BatchField.Genre))

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun SongTagBatchPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        SongTagBatchContent(SongTagBatchState.Editing(12, 2, previewStart, previewStart.form.copy(album = "Disque"), null, coverMixed = true, changed = true))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 800)
@Composable
private fun SongTagBatchReportDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) {
        SongTagBatchContent(
            SongTagBatchState.Done(
                saved = mapOf("/a.mp3" to SongTags()),
                failures = listOf(BatchFailure("/music/notes.ogg", SongTagFailure.Unsupported), BatchFailure("/music/b.mp3", SongTagFailure.CouldNotWrite)),
                stopped = true,
                notReached = 3,
            ),
        )
    }
}

@Preview(showBackground = true, heightDp = 400)
@Composable
private fun SongTagBatchRunningPreview() {
    ZettaiExplorerTheme(darkTheme = false) { SongTagBatchContent(SongTagBatchState.Running(5, 12, "05 Nuit blanche.mp3")) }
}
