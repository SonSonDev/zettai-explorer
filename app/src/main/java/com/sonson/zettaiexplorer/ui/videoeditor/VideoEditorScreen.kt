package com.sonson.zettaiexplorer.ui.videoeditor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.viewer.media.MediaPlayerState
import com.sonson.zettaiexplorer.ui.viewer.media.rememberMediaPlayer

/** The video editor: the picture with a play button, the two trim handles, the sound and size options, and the two ways to export. */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(viewModel: VideoEditorViewModel, onClose: () -> Unit, onStarted: (replace: Boolean) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player = rememberMediaPlayer()
    var askDiscard by remember { mutableStateOf(false) }
    val touched = state.savable

    BackHandler(enabled = touched) { askDiscard = true }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is VideoEditorEvent.Started -> onStarted(event.replace)
            }
        }
    }
    // The video is loaded paused, on its first frame; the trim handles then move the frame shown.
    LaunchedEffect(state.durationMs > 0L) {
        if (state.durationMs > 0L) player.play(viewModel.path, 0L, autoplay = false)
    }
    // Playing stops at the end of the part kept and goes back to its start.
    LaunchedEffect(player.positionMs, player.isPlaying) {
        val end = state.edit.endOf(state.durationMs)
        if (player.isPlaying && state.durationMs > 0L && player.positionMs >= end) {
            player.player.pause()
            player.seekTo(state.edit.startMs)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { if (touched) askDiscard = true else onClose() }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.editor_close))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding()) {
                    if (state.savable || state.durationMs > 0L) {
                        TrimControls(state, viewModel, player)
                        MuteRow(state, viewModel)
                        SizeChips(state, viewModel)
                    }
                    SaveRow(state, viewModel)
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).background(Color.Black), contentAlignment = Alignment.Center) {
            when {
                state.loading -> CircularProgressIndicator(color = Color.White)
                state.failed || player.failed -> Text(stringResource(R.string.video_editor_open_failed), color = Color.White, modifier = Modifier.padding(24.dp))
                else -> {
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { player.togglePlay() }) },
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayerSurface(player = player.player, surfaceType = SURFACE_TYPE_TEXTURE_VIEW, modifier = Modifier.aspectRatio(player.aspectRatio))
                        if (!player.isPlaying) {
                            Icon(
                                Glyphs.Play,
                                contentDescription = stringResource(R.string.video_play),
                                tint = Color.White,
                                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_body)) },
            confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.editor_discard_confirm), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.editor_discard_keep)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrimControls(state: VideoEditorState, viewModel: VideoEditorViewModel, player: MediaPlayerState) {
    val start = state.edit.startMs
    val end = state.edit.endOf(state.durationMs)
    val description = stringResource(R.string.video_editor_trim)
    // A wide side margin keeps the handles out of the system's Back gesture zone at the screen's edge.
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 4.dp)) {
        RangeSlider(
            value = start.toFloat()..end.toFloat(),
            onValueChange = { range ->
                val newStart = range.start.toLong()
                val newEnd = range.endInclusive.toLong()
                viewModel.setTrim(newStart, newEnd)
                // The picture follows the handle that moved, so the cut can be placed by eye.
                player.seekTo(if (newStart != start) newStart else newEnd)
            },
            valueRange = 0f..state.durationMs.toFloat(),
            modifier = Modifier.semantics { contentDescription = description },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(start), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.video_editor_kept, formatDuration(state.clipLengthMs)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(formatDuration(end), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The whole row is the switch, so the label is as easy to hit as the thumb. */
@Composable
private fun MuteRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = state.edit.muted, role = Role.Switch, onValueChange = viewModel::setMuted)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.video_editor_mute), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = state.edit.muted, onCheckedChange = null)
    }
}

@Composable
private fun SizeChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    val resize = state.edit.resize
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(resize == ResizeSpec.Original, { viewModel.setResize(ResizeSpec.Original) }, { Text(stringResource(R.string.editor_resize_original)) })
        listOf(75, 50, 25).forEach { percent ->
            FilterChip(resize == ResizeSpec.Percent(percent), { viewModel.setResize(ResizeSpec.Percent(percent)) }, { Text(stringResource(R.string.editor_resize_percent, percent)) })
        }
    }
    state.output?.let { size ->
        Text(
            stringResource(R.string.editor_output_size, size.width, size.height),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/** The copy is the main action, big and at the thumb; replacing the original is smaller and apart (the old video goes to the trash). */
@Composable
private fun SaveRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = viewModel::replaceOriginal, enabled = state.savable) { Text(stringResource(R.string.editor_replace)) }
        Box(Modifier.weight(1f))
        Button(onClick = viewModel::saveCopy, enabled = state.savable, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.video_editor_export_copy))
        }
    }
}
