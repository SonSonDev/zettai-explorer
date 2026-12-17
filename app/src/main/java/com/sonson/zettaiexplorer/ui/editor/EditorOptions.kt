package com.sonson.zettaiexplorer.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.sonson.zettaiexplorer.ui.theme.ControlledSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.domain.ColorAdjust
import com.sonson.zettaiexplorer.domain.CropAspect
import com.sonson.zettaiexplorer.domain.HideStyle
import com.sonson.zettaiexplorer.domain.PhotoFilter
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import kotlin.math.max
import kotlin.math.roundToInt

// The option panels of the image editor's tools, one per tab; the screen shows the one in use.
@Composable
internal fun CropOptions(state: EditorState, actions: EditorActions) {
    val aspects = listOf(
        CropAspect.Free to stringResource(R.string.editor_aspect_free),
        CropAspect.Original to stringResource(R.string.editor_aspect_original),
        CropAspect.Ratio(1, 1) to "1:1",
        CropAspect.Ratio(4, 3) to "4:3",
        CropAspect.Ratio(3, 2) to "3:2",
        CropAspect.Ratio(16, 9) to "16:9",
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        aspects.forEach { (aspect, label) ->
            FilterChip(selected = state.aspect == aspect, onClick = { actions.onAspect(aspect) }, label = { Text(label) })
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        ToolbarIcon(Glyphs.RotateLeft, R.string.editor_rotate_left, enabled = true, onClick = actions.onRotateLeft)
        ToolbarIcon(Glyphs.RotateRight, R.string.editor_rotate_right, enabled = true, onClick = actions.onRotateRight)
        ToolbarIcon(Glyphs.FlipHorizontal, R.string.editor_flip_horizontal, enabled = true, onClick = actions.onFlipHorizontal)
        ToolbarIcon(Glyphs.FlipVertical, R.string.editor_flip_vertical, enabled = true, onClick = actions.onFlipVertical)
    }
}

@Composable
internal fun ResizeOptions(state: EditorState, actions: EditorActions) {
    val resize = state.edit.resize
    val longest = state.size?.let { max(it.width, it.height) } ?: 0
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = resize == ResizeSpec.Original,
            onClick = { actions.onResize(ResizeSpec.Original) },
            label = { Text(stringResource(R.string.editor_resize_original)) },
        )
        listOf(75, 50, 25).forEach { percent ->
            FilterChip(
                selected = resize == ResizeSpec.Percent(percent),
                onClick = { actions.onResize(ResizeSpec.Percent(percent)) },
                label = { Text(stringResource(R.string.editor_resize_percent, percent)) },
            )
        }
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(3840, 1920, 1280, 800).filter { it < longest }.forEach { side ->
            FilterChip(
                selected = resize == ResizeSpec.LongSide(side),
                onClick = { actions.onResize(ResizeSpec.LongSide(side)) },
                label = { Text(stringResource(R.string.editor_resize_long, side)) },
            )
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

/** Three sliders, each from -100 to 100; a double reading of the value beside the name, and one reset for all three. */
@Composable
internal fun LightOptions(state: EditorState, actions: EditorActions) {
    val adjust = state.shownEdit.adjust
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        AdjustSlider(R.string.editor_brightness, adjust.brightness, { actions.onDragAdjust(adjust.copy(brightness = it)) }, actions.onEndAdjust)
        AdjustSlider(R.string.editor_contrast, adjust.contrast, { actions.onDragAdjust(adjust.copy(contrast = it)) }, actions.onEndAdjust)
        AdjustSlider(R.string.editor_saturation, adjust.saturation, { actions.onDragAdjust(adjust.copy(saturation = it)) }, actions.onEndAdjust)
        QuietButton(onClick = actions.onResetAdjust, enabled = !state.edit.adjust.isNeutral, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.editor_reset))
        }
    }
}

@Composable
private fun AdjustSlider(label: Int, value: Int, onChange: (Int) -> Unit, onFinished: () -> Unit) {
    val name = stringResource(label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(96.dp))
        ControlledSlider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            onValueChangeFinished = onFinished,
            valueRange = -ColorAdjust.Range.toFloat()..ColorAdjust.Range.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = name },
        )
        Text(
            value.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(40.dp),
        )
    }
}

/** One chip per look; the picture behind shows the choice at once. */
@Composable
internal fun FilterOptions(state: EditorState, actions: EditorActions) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhotoFilter.entries.forEach { filter ->
            FilterChip(
                selected = state.edit.filter == filter,
                onClick = { actions.onFilter(filter) },
                label = { Text(stringResource(filterName(filter))) },
            )
        }
    }
}

/** The style of the next zone, and the one instruction: the zone is drawn on the picture itself, undo takes the last one off. */
@Composable
internal fun HideOptions(state: EditorState, actions: EditorActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(state.hideStyle == HideStyle.Pixelate, { actions.onHideStyle(HideStyle.Pixelate) }, { Text(stringResource(R.string.editor_hide_pixelate)) })
        FilterChip(state.hideStyle == HideStyle.Blur, { actions.onHideStyle(HideStyle.Blur) }, { Text(stringResource(R.string.editor_hide_blur)) })
    }
    Text(
        stringResource(R.string.editor_hide_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

private fun filterName(filter: PhotoFilter): Int = when (filter) {
    PhotoFilter.None -> R.string.editor_filter_none
    PhotoFilter.Mono -> R.string.editor_filter_mono
    PhotoFilter.Sepia -> R.string.editor_filter_sepia
    PhotoFilter.Vivid -> R.string.editor_filter_vivid
    PhotoFilter.Warm -> R.string.editor_filter_warm
    PhotoFilter.Cool -> R.string.editor_filter_cool
    PhotoFilter.Fade -> R.string.editor_filter_fade
}
