package com.sonson.zettaiexplorer.ui.videoeditor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.GifFpsChoices
import com.sonson.zettaiexplorer.domain.GifSideChoices
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.VideoSpeedChoices
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.domain.gifMaxClipMillis
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton

// The option rows under the video editor's preview: mode, crop, GIF, sound, speed, size and the save row.

/** What to make: the edited video, or a GIF of the part kept. */
@Composable
internal fun ModeChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun CropOptions(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun GifOptions(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun GifSaveRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
        PrimaryButton(onClick = viewModel::saveCopy, enabled = state.savable, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.video_editor_create_gif))
        }
    }
}

/** The whole row is the switch, so the label is as easy to hit as the thumb. */
@Composable
internal fun MuteRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun SpeedChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun SizeChips(state: VideoEditorState, viewModel: VideoEditorViewModel) {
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
internal fun SaveRow(state: VideoEditorState, viewModel: VideoEditorViewModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        QuietButton(onClick = viewModel::replaceOriginal, enabled = state.savable) { Text(stringResource(R.string.editor_replace)) }
        Box(Modifier.weight(1f))
        PrimaryButton(onClick = viewModel::saveCopy, enabled = state.savable, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.video_editor_export_copy))
        }
    }
}
