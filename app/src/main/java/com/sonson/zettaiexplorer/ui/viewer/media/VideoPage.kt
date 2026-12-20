package com.sonson.zettaiexplorer.ui.viewer.media

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.sonson.zettaiexplorer.ui.theme.ControlledSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.PlaybackSpeeds
import com.sonson.zettaiexplorer.domain.VideoFit
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.domain.speedLabel
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.Motion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** A double tap on the right half of a video goes forward by this much, on the left half back by the same. */
const val SkipMillis = 10_000L

/** A finger held this long on the picture starts the fast playback. */
private const val HoldDelayMillis = 400L

/** A skip the user just made, shown for a moment on the side it was made: [forward] true for the right. [id] tells two skips apart. */
data class SkipFlash(val forward: Boolean, val id: Long)

/** The brightness (left half) or the volume (right half) being changed by a vertical drag, as a whole percentage. */
data class LevelFlash(val brightness: Boolean, val percent: Int)

/** What a finger does on the picture, beyond the tap that shows or hides the controls. */
class VideoGestures(
    val onTap: () -> Unit,
    val onDoubleTap: (forward: Boolean) -> Unit,
    /** True when a finger has been held on the picture long enough to play faster, false when it lets go. */
    val onHold: (Boolean) -> Unit,
    /** A vertical drag starts on the left half (brightness) or the right half (volume). */
    val onDragStart: (left: Boolean) -> Unit,
    /** The drag so far, upward as a share of the screen height (negative for downward). */
    val onDrag: (left: Boolean, upFraction: Float) -> Unit,
    val onDragEnd: () -> Unit,
    /** Two fingers spread or closed: the end distance over the start distance. */
    val onPinch: (ratio: Float) -> Unit,
)

/**
 * A video as a page of the viewer. Its first frame is drawn at once (it also fills the neighbouring pages while swiping); when the
 * page is [active] the shared player's picture replaces it. A tap shows or hides the controls, a double tap on the right or the left
 * half skips forward or back, a held finger plays faster, a vertical drag changes the brightness (left) or the volume (right), two
 * fingers fit or fill the screen. The picture uses a texture view (not a surface view) so that it fades and slides with the screen.
 *
 * `PlayerSurface` is still marked `@UnstableApi` in Media3 1.11.1, hence the opt-in (limited to the media viewer).
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPage(
    file: File,
    active: Boolean,
    player: MediaPlayerState,
    gestures: VideoGestures,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(gestures)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(active) {
                var held = false
                detectTapGestures(
                    onPress = {
                        held = false
                        if (active) {
                            coroutineScope {
                                val hold = launch {
                                    delay(HoldDelayMillis)
                                    held = true
                                    current.onHold(true)
                                }
                                tryAwaitRelease()
                                hold.cancel()
                                if (held) current.onHold(false)
                            }
                        }
                    },
                    // A finger held and let go is not a tap: it would show or hide the controls after the fast playback.
                    onTap = { if (!held) current.onTap() },
                    onDoubleTap = { offset -> if (active) current.onDoubleTap(offset.x > size.width / 2f) },
                )
            }
            .pointerInput(active) {
                if (!active) return@pointerInput
                var left = true
                var travelled = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        left = offset.x < size.width / 2f
                        travelled = 0f
                        current.onDragStart(left)
                    },
                    onDragEnd = { current.onDragEnd() },
                    onDragCancel = { current.onDragEnd() },
                    onVerticalDrag = { change, amount ->
                        change.consume()
                        travelled += amount
                        current.onDrag(left, -travelled / size.height)
                    },
                )
            }
            .pointerInput(active) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var startDistance = 0f
                    var lastDistance = 0f
                    do {
                        val event = awaitPointerEvent()
                        val down = event.changes.filter { it.pressed }
                        if (down.size >= 2) {
                            val distance = (down[0].position - down[1].position).getDistance()
                            if (startDistance == 0f) startDistance = distance
                            lastDistance = distance
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (startDistance > 0f) current.onPinch(lastDistance / startDistance)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val filling = active && player.fit == VideoFit.Fill
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = if (filling) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (active && !player.failed) {
            // PlayerSurface stretches to whatever size it is given, so give it the video's own aspect ratio, then scale it up to fill.
            val width = min(constraints.maxWidth.toFloat(), constraints.maxHeight * player.aspectRatio)
            val height = width / player.aspectRatio
            val fillScale = if (width > 0f && height > 0f) max(constraints.maxWidth / width, constraints.maxHeight / height) else 1f
            val scale by animateFloatAsState(if (filling) fillScale else 1f, tween(Motion.ScreenMillis), label = "video-fit")
            PlayerSurface(
                player = player.player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier.aspectRatio(player.aspectRatio).graphicsLayer { scaleX = scale; scaleY = scale },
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
        enter = fadeIn(tween(Motion.ScreenExitMillis)),
        exit = fadeOut(tween(Motion.ScreenMillis)),
        modifier = modifier.fillMaxSize(),
    ) {
        val forward = flash?.forward ?: true
        Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = if (forward) Alignment.CenterEnd else Alignment.CenterStart) {
            Pill(stringResource(if (forward) R.string.video_skip_forward else R.string.video_skip_back, SkipMillis / 1000))
        }
    }
}

/** A short message on a dark pill, the look of every passing indicator over the picture. */
@Composable
private fun Pill(text: String, icon: ImageVector? = null) {
    Row(
        Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** "Brightness 60 %" or "Volume 40 %" at the top of the picture while a vertical drag changes it. */
@Composable
fun LevelFlashOverlay(flash: LevelFlash?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = flash != null,
        enter = fadeIn(tween(Motion.ScreenExitMillis)),
        exit = fadeOut(tween(Motion.ScreenMillis)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize().padding(top = 96.dp), contentAlignment = Alignment.TopCenter) {
            val shown = flash
            if (shown != null) {
                Pill(
                    stringResource(if (shown.brightness) R.string.level_brightness else R.string.level_volume, shown.percent),
                    if (shown.brightness) Glyphs.Light else Glyphs.Audio,
                )
            }
        }
    }
}

/** "2×" at the top of the picture while a held finger plays it faster. */
@Composable
fun HoldSpeedOverlay(visible: Boolean, speed: Float, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(Motion.ScreenExitMillis)),
        exit = fadeOut(tween(Motion.ScreenMillis)),
        modifier = modifier.fillMaxSize(),
    ) {
        Box(Modifier.fillMaxSize().padding(top = 96.dp), contentAlignment = Alignment.TopCenter) { Pill(speedLabel(speed)) }
    }
}

/**
 * The one bar at the bottom, shown by a tap: for a video the play or pause button, the position, the seek bar and the duration; for a
 * picture nothing but the button at the end that opens the actions. [onTouch] is called for every press, so the bar does not hide
 * under a finger.
 */
@Composable
fun ViewerBottomBar(
    player: MediaPlayerState?,
    onTouch: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    starred: Boolean = false,
    onFavourite: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (player != null) {
            val label = stringResource(if (player.isPlaying) R.string.video_pause else R.string.video_play)
            IconButton(
                onClick = {
                    onTouch()
                    player.togglePlay()
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(if (player.isPlaying) Glyphs.Pause else Glyphs.Play, contentDescription = label, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Text(formatDuration(player.positionMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
            ControlledSlider(
                value = if (player.durationMs > 0) player.positionMs.coerceIn(0L, player.durationMs).toFloat() else 0f,
                onValueChange = {
                    onTouch()
                    player.seekTo(it.toLong())
                },
                valueRange = 0f..player.durationMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Text(formatDuration(player.durationMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
        } else {
            Spacer(Modifier.weight(1f))
        }
        // The two most used actions are one tap away; the rest stays in the sheet behind "more".
        if (onFavourite != null) IconButton(onClick = { onTouch(); onFavourite() }, modifier = Modifier.size(48.dp)) {
            Icon(
                if (starred) Icons.Default.Star else Glyphs.StarOutline,
                contentDescription = stringResource(R.string.action_favourite),
                tint = Color.White,
            )
        }
        if (onShare != null) IconButton(onClick = { onTouch(); onShare() }, modifier = Modifier.size(48.dp)) {
            Icon(Glyphs.Share, contentDescription = stringResource(R.string.action_share), tint = Color.White)
        }
        IconButton(onClick = onMore, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more), tint = Color.White)
        }
    }
}

/** While the bar is hidden, a 2 dp line along the bottom edge says how far the video is. */
@Composable
fun ProgressHairline(player: MediaPlayerState, modifier: Modifier = Modifier) {
    val fraction = if (player.durationMs > 0) (player.positionMs.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
    Box(modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.25f))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Color.White.copy(alpha = 0.9f)))
    }
}
