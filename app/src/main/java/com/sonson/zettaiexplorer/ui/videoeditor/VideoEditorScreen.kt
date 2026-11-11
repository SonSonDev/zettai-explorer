package com.sonson.zettaiexplorer.ui.videoeditor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Constraints
import android.graphics.Bitmap
import androidx.media3.exoplayer.SeekParameters
import com.sonson.zettaiexplorer.domain.TrimTarget
import com.sonson.zettaiexplorer.domain.frameStepMs
import com.sonson.zettaiexplorer.domain.nudged
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.GifFpsChoices
import com.sonson.zettaiexplorer.domain.GifSideChoices
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.VideoSpeedChoices
import com.sonson.zettaiexplorer.domain.gifMaxClipMillis
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.ui.editor.CropOverlay
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.viewer.media.MediaPlayerState
import com.sonson.zettaiexplorer.ui.viewer.media.rememberMediaPlayer
import kotlinx.coroutines.delay

/** How often playing checks whether the end of the part kept has been reached. */
private const val PreviewTickMillis = 25L

/** From this close to the end, playing again starts over instead of stopping at once. */
private const val RestartMarginMillis = 100L

/** The video editor: the picture with a play button, the two trim handles, the sound and size options, and the two ways to export. */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoEditorScreen(viewModel: VideoEditorViewModel, onClose: () -> Unit, onStarted: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player = rememberMediaPlayer()
    val thumbnails by viewModel.thumbnails.collectAsStateWithLifecycle()
    var askDiscard by remember { mutableStateOf(false) }
    val touched = state.savable

    BackHandler(enabled = touched) { askDiscard = true }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is VideoEditorEvent.Started -> onStarted()
            }
        }
    }
    // The video is loaded paused, on its first frame; the trim handles then move the frame shown.
    LaunchedEffect(state.durationMs > 0L) {
        if (state.durationMs > 0L) player.play(viewModel.path, 0L, autoplay = false)
    }
    LaunchedEffect(state.edit.speed, state.gifMode) { player.player.setPlaybackSpeed(if (state.gifMode) 1f else state.edit.speed) }
    // The preview plays what will be exported: without the sound when it is removed, and always without it for a GIF.
    LaunchedEffect(state.edit.muted, state.gifMode) { player.player.volume = if (state.edit.muted || state.gifMode) 0f else 1f }
    // A seek lands on the very picture asked for (not the key picture before it), so the cut and the picture-by-picture steps are exact.
    LaunchedEffect(player) { player.player.setSeekParameters(SeekParameters.EXACT) }
    // Once the video is ready its first picture is asked for again: if the decoder was still held by another player when it was loaded, the picture
    // of a paused video is never drawn.
    LaunchedEffect(player.durationMs) {
        if (player.durationMs > 0L && !player.isPlaying) player.seekTo(state.edit.startMs)
    }
    // Playing the part kept: it stops exactly at its end (the last picture stays, so the cut can be judged) and the position is followed closely.
    LaunchedEffect(player.isPlaying, state.edit.startMs, state.edit.endMs, state.durationMs) {
        val end = state.edit.endOf(state.durationMs)
        while (player.isPlaying && state.durationMs > 0L) {
            val position = player.player.currentPosition
            if (position >= end) {
                player.player.pause()
                player.seekTo(end)
                break
            }
            player.positionMs = position
            delay(PreviewTickMillis)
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
                    if (state.durationMs > 0L) {
                        ModeChips(state, viewModel)
                        TrimControls(state, viewModel, player, thumbnails)
                        if (state.gifMode) {
                            GifOptions(state, viewModel)
                        } else if (state.cropping) {
                            CropOptions(state, viewModel)
                        } else {
                            SpeedChips(state, viewModel)
                            MuteRow(state, viewModel)
                            SizeChips(state, viewModel)
                        }
                    }
                    if (state.gifMode) GifSaveRow(state, viewModel) else SaveRow(state, viewModel)
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).background(Color.Black), contentAlignment = Alignment.Center) {
            when {
                state.loading -> CircularProgressIndicator(color = Color.White)
                state.failed || player.failed -> Text(stringResource(R.string.video_editor_open_failed), color = Color.White, modifier = Modifier.padding(24.dp))
                // A margin all round: the crop frame's handles must not sit against the screen's edge, where the system's Back gesture would take the touch.
                else -> BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
                    // Where the picture sits in the room there is, for the crop frame to be drawn over it.
                    val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                    val fitted = if (room.width / room.height > player.aspectRatio) Size(room.height * player.aspectRatio, room.height) else Size(room.width, room.width / player.aspectRatio)
                    val drawn = Rect(
                        (room.width - fitted.width) / 2f, (room.height - fitted.height) / 2f,
                        (room.width + fitted.width) / 2f, (room.height + fitted.height) / 2f,
                    )
                    Box(
                        Modifier.fillMaxSize().pointerInput(state.cropping) {
                            // While the frame is being placed a touch belongs to it; otherwise a tap plays and pauses.
                            if (!state.cropping) detectTapGestures(onTap = { player.previewToggle(state.edit.startMs, state.edit.endOf(state.durationMs)) })
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        // The whole picture while the crop is being placed; otherwise what will be exported (the part inside the crop, a GIF being whole).
                        VideoSurface(player, if (state.cropping || state.gifMode) CropRect.Full else state.edit.crop)
                        if (!player.isPlaying) {
                            Icon(
                                Glyphs.Play,
                                contentDescription = stringResource(R.string.video_play),
                                tint = Color.White,
                                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(16.dp),
                            )
                        }
                    }
                    // The crop frame, dragged in the crop tool; outside it the picture itself is cropped.
                    if (state.cropping) {
                        CropOverlay(state.shownCrop, drawn, viewModel::dragCrop, viewModel::endCrop, interactive = true)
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

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun TrimControls(state: VideoEditorState, viewModel: VideoEditorViewModel, player: MediaPlayerState, thumbnails: List<Bitmap?>) {
    val start = state.edit.startMs
    val end = state.edit.endOf(state.durationMs)
    val description = stringResource(R.string.video_editor_trim)
    var active by remember { mutableStateOf(TrimTarget.Position) }
    PreviewBar(player, start, end)
    // A side margin keeps the handles out of the system's Back gesture zone at the screen's edge.
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 4.dp)) {
        TrimBar(
            durationMs = state.durationMs,
            startMs = start,
            endMs = end,
            positionMs = player.positionMs,
            thumbnails = thumbnails,
            active = active,
            onGrab = { active = it },
            onTrim = { newStart, newEnd, moved ->
                // Moving a handle stops the preview: the picture must show where the cut is, and follows the handle that moved.
                if (player.isPlaying) player.player.pause()
                val trimmed = state.edit.trimmedTo(newStart, newEnd, state.durationMs)
                viewModel.setTrim(newStart, newEnd)
                player.seekTo(if (moved == TrimTarget.Start) trimmed.startMs else trimmed.endOf(state.durationMs))
            },
            onScrub = { ms ->
                if (player.isPlaying) player.player.pause()
                player.seekTo(ms)
            },
            modifier = Modifier.semantics { contentDescription = description },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(start), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.video_editor_kept, formatDuration(state.clipLengthMs)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(formatDuration(end), style = MaterialTheme.typography.labelLarge)
        }
    }
    FrameSteps(active, { active = it }) { frames ->
        if (player.isPlaying) player.player.pause()
        val step = nudged(active, frames, frameStepMs(player.player.videoFormat?.frameRate), state.edit, player.player.currentPosition, state.durationMs)
        if (active != TrimTarget.Position) viewModel.setTrim(step.edit.startMs, step.edit.endOf(state.durationMs))
        player.seekTo(step.positionMs)
    }
}

/** Which of the two handles or the playhead the steps move, and the two buttons that move it by one picture (held down, they repeat). */
@Composable
private fun FrameSteps(active: TrimTarget, onActive: (TrimTarget) -> Unit, onStep: (frames: Int) -> Unit) {
    val targets = listOf(
        TrimTarget.Start to R.string.video_editor_target_start,
        TrimTarget.Position to R.string.video_editor_target_position,
        TrimTarget.End to R.string.video_editor_target_end,
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { (target, label) -> FilterChip(active == target, { onActive(target) }, { Text(stringResource(label)) }) }
        }
        StepButton("‹", R.string.video_editor_frame_back) { onStep(-1) }
        StepButton("›", R.string.video_editor_frame_next) { onStep(1) }
    }
}

/** A step button: one step at a tap, then a step every [RepeatMillis] while it is held after [HoldMillis]. */
@Composable
private fun StepButton(glyph: String, description: Int, onStep: () -> Unit) {
    val label = stringResource(description)
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    Box(
        Modifier
            .size(48.dp)
            .semantics { contentDescription = label; role = Role.Button }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    step()
                    val repeating = scope.launch {
                        delay(HoldMillis)
                        while (true) {
                            step()
                            delay(RepeatMillis)
                        }
                    }
                    tryAwaitRelease()
                    repeating.cancel()
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, style = MaterialTheme.typography.headlineMedium)
    }
}

private const val HoldMillis = 400L
private const val RepeatMillis = 70L

/**
 * The video's picture on a surface, cut to [crop] (fractions of the whole picture): the surface is stretched so that the part kept fills the
 * box and what lies outside it is clipped away. With the whole picture this is a plain surface.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: MediaPlayerState, crop: CropRect) {
    Box(Modifier.aspectRatio(player.aspectRatio * crop.width / crop.height).clipToBounds()) {
        PlayerSurface(
            player = player.player,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            modifier = Modifier.layout { measurable, constraints ->
                val width = (constraints.maxWidth / crop.width).roundToInt()
                val height = (constraints.maxHeight / crop.height).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place((-crop.left * width).roundToInt(), (-crop.top * height).roundToInt()) }
            },
        )
    }
}

/** Plays the part kept from its start: a button, how far along it is, and its length, so the first and last picture can be checked before exporting. */
@Composable
private fun PreviewBar(player: MediaPlayerState, start: Long, end: Long) {
    val length = (end - start).coerceAtLeast(1L)
    val played = (player.positionMs - start).coerceIn(0L, length)
    val playing = player.isPlaying
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { player.previewToggle(start, end) }) {
            Icon(
                if (playing) Glyphs.Pause else Glyphs.Play,
                contentDescription = stringResource(if (playing) R.string.video_pause else R.string.video_editor_preview),
            )
        }
        Text(
            stringResource(R.string.video_editor_preview_time, formatDuration(played), formatDuration(length)),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/**
 * Plays the part kept, or pauses. From anywhere outside it, or from its very end, playing starts at its start: so one tap always shows the
 * cut from the first picture to the last.
 */
private fun MediaPlayerState.previewToggle(start: Long, end: Long) {
    if (player.isPlaying) {
        player.pause()
        return
    }
    val now = player.currentPosition
    if (now < start || now >= end - RestartMarginMillis) seekTo(start)
    player.play()
}

/** What to make: the edited video, or a GIF of the part kept. */
@Composable
private fun ModeChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            !state.gifMode && !state.cropping,
            {
                viewModel.setGifMode(false)
                viewModel.setCropping(false)
            },
            { Text(stringResource(R.string.video_editor_mode_video)) },
        )
        if (state.size != null) FilterChip(state.cropping, { viewModel.setCropping(true) }, { Text(stringResource(R.string.video_editor_mode_crop)) })
        FilterChip(state.gifMode, { viewModel.setGifMode(true) }, { Text(stringResource(R.string.video_editor_mode_gif)) })
    }
}

/** The shape the frame is held to, and a way back to the whole picture; the result line under the chips already shows the cropped size. */
@Composable
private fun CropOptions(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    val aspects = listOf(
        CropAspect.Free to stringResource(R.string.editor_aspect_free),
        CropAspect.Original to stringResource(R.string.editor_aspect_original),
        CropAspect.Ratio(1, 1) to "1:1",
        CropAspect.Ratio(4, 3) to "4:3",
        CropAspect.Ratio(3, 2) to "3:2",
        CropAspect.Ratio(16, 9) to "16:9",
        CropAspect.Ratio(9, 16) to "9:16",
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        aspects.forEach { (aspect, label) ->
            FilterChip(selected = state.cropAspect == aspect, onClick = { viewModel.setCropAspect(aspect) }, label = { Text(label) })
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        state.output?.let { size ->
            Text(
                stringResource(R.string.video_editor_result, size.width, size.height, formatDuration(state.outputLengthMs)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        QuietButton(onClick = viewModel::resetCrop, enabled = state.edit.crop != CropRect.Full) { Text(stringResource(R.string.editor_reset)) }
    }
}

/** The GIF's rate and size, the result in pixels and pictures, and a word when the part is too long. */
@Composable
private fun GifOptions(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GifFpsChoices.forEach { fps ->
            FilterChip(state.gifFps == fps, { viewModel.setGifFps(fps) }, { Text(stringResource(R.string.gif_fps, fps)) })
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GifSideChoices.forEach { side ->
            FilterChip(state.gifSide == side, { viewModel.setGifSide(side) }, { Text(stringResource(R.string.editor_resize_long, side)) })
        }
    }
    val size = state.output
    if (state.gifTooLong) {
        Text(
            stringResource(R.string.gif_too_long, (gifMaxClipMillis(state.gifFps) / 1000).toInt()),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    } else if (size != null) {
        Text(
            stringResource(R.string.gif_result, size.width, size.height, state.gifFrames),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

/** A GIF is only ever a new file, so there is one action. */
@Composable
private fun GifSaveRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
        PrimaryButton(onClick = viewModel::saveCopy, enabled = state.savable, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.video_editor_create_gif))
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

/** How fast the video plays; the preview above already plays at the chosen speed. */
@Composable
private fun SpeedChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.video_editor_speed), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
        VideoSpeedChoices.forEach { speed ->
            FilterChip(state.edit.speed == speed, { viewModel.setSpeed(speed) }, { Text(stringResource(R.string.video_editor_speed_value, speed.toString().removeSuffix(".0"))) })
        }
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
            stringResource(R.string.video_editor_result, size.width, size.height, formatDuration(state.outputLengthMs)),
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
        QuietButton(onClick = viewModel::replaceOriginal, enabled = state.savable) { Text(stringResource(R.string.editor_replace)) }
        Box(Modifier.weight(1f))
        PrimaryButton(onClick = viewModel::saveCopy, enabled = state.savable, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.video_editor_export_copy))
        }
    }
}
