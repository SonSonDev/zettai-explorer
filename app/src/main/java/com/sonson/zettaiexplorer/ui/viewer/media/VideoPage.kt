package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.Motion
import java.io.File

/** A double tap on the right half of a video goes forward by this much, on the left half back by the same. */
const val SkipMillis = 10_000L

/** A skip the user just made, shown for a moment on the side it was made: [forward] true for the right. [id] tells two skips apart. */
data class SkipFlash(val forward: Boolean, val id: Long)

/**
 * A video as a page of the viewer. Its first frame is drawn at once (it also fills the neighbouring pages while swiping); when the
 * page is [active] the shared player's picture replaces it. A tap shows or hides the controls, a double tap on the right or the left
 * half skips forward or back. The picture uses a texture view (not a surface view) so that it fades and slides with the screen.
 *
 * `PlayerSurface` is still marked `@UnstableApi` in Media3 1.11.1, hence the opt-in (limited to the media viewer).
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPage(
    file: File,
    active: Boolean,
    player: MediaPlayerState,
    onTap: () -> Unit,
    onDoubleTap: (forward: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .pointerInput(active) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { offset -> if (active) onDoubleTap(offset.x > size.width / 2f) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(model = file, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        if (active && !player.failed) {
            // PlayerSurface stretches to whatever size it is given, so give it the video's own aspect ratio.
            PlayerSurface(
                player = player.player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier.aspectRatio(player.aspectRatio),
            )
        }
        if (active && player.failed) {
            Text(stringResource(R.string.error_video), color = Color.White, modifier = Modifier.padding(24.dp))
        }
    }
}

/** "+10 s" or "-10 s" on the side of the screen where the double tap was made, fading in and out. */
@Composable
fun SkipFlashOverlay(flash: SkipFlash?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = flash != null,
        enter = fadeIn(androidx.compose.animation.core.tween(Motion.ScreenExitMillis)),
        exit = fadeOut(androidx.compose.animation.core.tween(Motion.ScreenMillis)),
        modifier = modifier.fillMaxSize(),
    ) {
        val forward = flash?.forward ?: true
        Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = if (forward) Alignment.CenterEnd else Alignment.CenterStart) {
            Text(
                text = stringResource(if (forward) R.string.video_skip_forward else R.string.video_skip_back, SkipMillis / 1000),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/** The video's controls: position and duration around a seek bar, then previous, play or pause, next. */
@Composable
fun VideoControls(
    player: MediaPlayerState,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(formatDuration(player.positionMs), color = Color.White, modifier = Modifier.padding(horizontal = 8.dp))
            Slider(
                value = if (player.durationMs > 0) player.positionMs.coerceIn(0L, player.durationMs).toFloat() else 0f,
                onValueChange = { player.seekTo(it.toLong()) },
                valueRange = 0f..player.durationMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.weight(1f),
            )
            Text(formatDuration(player.durationMs), color = Color.White, modifier = Modifier.padding(horizontal = 8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            ControlButton(Glyphs.SkipPrevious, R.string.video_previous, enabled = hasPrevious, onClick = onPrevious)
            ControlButton(
                icon = if (player.isPlaying) Glyphs.Pause else Glyphs.Play,
                label = if (player.isPlaying) R.string.video_pause else R.string.video_play,
                size = 56,
                onClick = player::togglePlay,
            )
            ControlButton(Glyphs.SkipNext, R.string.video_next, enabled = hasNext, onClick = onNext)
        }
    }
}

@Composable
private fun ControlButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, enabled: Boolean = true, size: Int = 48, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(size.dp)) {
        Icon(
            icon,
            contentDescription = stringResource(label),
            tint = if (enabled) Color.White else Color.White.copy(alpha = 0.38f),
            modifier = Modifier.size((size / 2 + 4).dp),
        )
    }
}
