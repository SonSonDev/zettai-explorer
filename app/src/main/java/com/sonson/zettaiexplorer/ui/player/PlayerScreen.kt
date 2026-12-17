package com.sonson.zettaiexplorer.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.sonson.zettaiexplorer.ui.theme.ControlledSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.formatDuration
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.playback.PlayerState
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import kotlinx.coroutines.delay

private const val PositionRefreshMillis = 250L

/** Below this height (a short window or a big font) the usual phone layout would squeeze the picture away, so the page scrolls instead. */
private val TallWindow = 520.dp

/** Stateful side of the player screen: reads the controller, keeps the seek bar's position fresh while the screen is up. */
@Composable
fun PlayerScreen(controller: PlayerController, onEditTags: (path: String) -> Unit, onBack: () -> Unit, canEdit: (path: String) -> Boolean = { true }) {
    val state by controller.state.collectAsStateWithLifecycle()
    var positionMs by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(controller) {
        while (true) {
            if (!dragging) positionMs = controller.positionMs()
            delay(PositionRefreshMillis)
        }
    }
    // The player was closed from here or from the notification: nothing left to show.
    LaunchedEffect(state.active) { if (!state.active) onBack() }
    PlayerContent(
        state = state,
        positionMs = positionMs,
        onBack = onBack,
        onEditTags = { onEditTags(state.path) },
        editable = canEdit(state.path),
        onSeekStart = { dragging = true },
        onSeek = { positionMs = it },
        onSeekEnd = {
            controller.seekTo(positionMs)
            dragging = false
        },
        onTogglePlay = controller::togglePlay,
        onPrevious = controller::previous,
        onNext = controller::next,
        onRepeat = controller::cycleRepeat,
        onShuffle = controller::toggleShuffle,
        onClose = {
            controller.close()
            onBack()
        },
    )
}

/** The seek bar's and the transport buttons' callbacks, bundled so the three layouts pass one thing. */
private class PlayerActions(
    val onSeekStart: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onSeekEnd: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onRepeat: () -> Unit,
    val onShuffle: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerContent(
    state: PlayerState,
    positionMs: Long,
    onBack: () -> Unit = {},
    onEditTags: () -> Unit = {},
    editable: Boolean = true,
    onSeekStart: () -> Unit = {},
    onSeek: (Long) -> Unit = {},
    onSeekEnd: () -> Unit = {},
    onTogglePlay: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onRepeat: () -> Unit = {},
    onShuffle: () -> Unit = {},
    onClose: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.player_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up)) }
                },
                actions = {
                    if (state.count > 1) {
                        Text(
                            stringResource(R.string.viewer_position, state.index + 1, state.count),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (editable && state.path.isNotEmpty()) {
                        IconButton(onClick = onEditTags) { Icon(Glyphs.Pencil, contentDescription = stringResource(R.string.songtags_title)) }
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.player_close)) }
                },
            )
        },
    ) { padding ->
        val actions = PlayerActions(onSeekStart, onSeek, onSeekEnd, onTogglePlay, onPrevious, onNext, onRepeat, onShuffle)
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            when {
                // Wide and short: the picture on the left, the rest on the right, which scrolls at a large font.
                maxWidth > maxHeight -> Row(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Artwork(state.artwork, Modifier.fillMaxSize().aspectRatio(1f, matchHeightConstraintsFirst = true))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                        TrackInfo(state)
                        SeekBar(state.durationMs, positionMs, actions, Modifier.padding(top = 16.dp))
                        Controls(state, actions, Modifier.padding(top = 8.dp))
                    }
                }
                // A short portrait window or a big font: nothing may be cut, so the page scrolls.
                maxHeight < TallWindow -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Artwork(state.artwork, Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f))
                    TrackInfo(state, Modifier.padding(top = 24.dp))
                    SeekBar(state.durationMs, positionMs, actions, Modifier.padding(top = 16.dp))
                    Controls(state, actions, Modifier.padding(top = 8.dp))
                }
                // The usual phone: the picture takes the room that is left; title, seek bar and controls sit in the lower part,
                // within the thumb's reach, so there is no empty strip at the bottom.
                else -> Column(
                    Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        Artwork(state.artwork, Modifier.size(minOf(maxWidth, maxHeight, 420.dp)))
                    }
                    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
                        TrackInfo(state)
                        SeekBar(state.durationMs, positionMs, actions, Modifier.padding(top = 16.dp))
                        Controls(state, actions, Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}

/** Title, then artist and album, left-aligned on the edge of the picture; the error line when the file could not be read. */
@Composable
private fun TrackInfo(state: PlayerState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text(state.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val details = listOf(state.artist, state.album).filter { it.isNotEmpty() }.joinToString(" · ")
        if (details.isNotEmpty()) {
            Text(
                details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (state.failed) {
            Text(
                stringResource(R.string.player_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun SeekBar(durationMs: Long, positionMs: Long, actions: PlayerActions, modifier: Modifier = Modifier) {
    val position = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
    val seekDescription = stringResource(R.string.player_seek)
    Column(modifier.fillMaxWidth()) {
        ControlledSlider(
            value = position.toFloat(),
            onValueChange = {
                actions.onSeekStart()
                actions.onSeek(it.toLong())
            },
            onValueChangeFinished = actions.onSeekEnd,
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            enabled = durationMs > 0,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = seekDescription },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(position), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatDuration(durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Controls(state: PlayerState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        ControlButton(Glyphs.Shuffle, R.string.player_shuffle, tint = if (state.shuffle) accent else quiet, onClick = actions.onShuffle)
        ControlButton(Glyphs.SkipPrevious, R.string.video_previous, enabled = state.hasPrevious, onClick = actions.onPrevious)
        // The one primary action: a filled disc, the largest target on the screen.
        IconButton(onClick = actions.onTogglePlay, modifier = Modifier.size(72.dp).background(accent, CircleShape)) {
            Icon(
                if (state.playing) Glyphs.Pause else Glyphs.Play,
                contentDescription = stringResource(if (state.playing) R.string.video_pause else R.string.video_play),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(36.dp),
            )
        }
        ControlButton(Glyphs.SkipNext, R.string.video_next, enabled = state.hasNext, onClick = actions.onNext)
        val (repeatIcon, repeatLabel) = when (state.repeatMode) {
            Player.REPEAT_MODE_ALL -> Glyphs.Repeat to R.string.player_repeat_all
            Player.REPEAT_MODE_ONE -> Glyphs.RepeatOne to R.string.player_repeat_one
            else -> Glyphs.Repeat to R.string.player_repeat_off
        }
        ControlButton(repeatIcon, repeatLabel, tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) quiet else accent, onClick = actions.onRepeat)
    }
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    label: Int,
    enabled: Boolean = true,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(
            icon,
            contentDescription = stringResource(label),
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(28.dp),
        )
    }
}

/** The picture embedded in the file, or a quiet placeholder with the audio icon when it has none. */
@Composable
internal fun Artwork(data: ByteArray?, modifier: Modifier = Modifier) {
    Box(modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (data != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(data).build(),
                contentDescription = stringResource(R.string.player_artwork),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Glyphs.Audio, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxSize(0.4f))
        }
    }
}

private val previewState = PlayerState(
    active = true, playing = true, title = "Gymnopédie No. 1", artist = "Erik Satie", album = "Piano works",
    durationMs = 195_000, index = 2, count = 12, hasPrevious = true, hasNext = true, repeatMode = Player.REPEAT_MODE_ALL, shuffle = true,
)

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun PlayerPreview() {
    ZettaiExplorerTheme(darkTheme = false) { PlayerContent(previewState, positionMs = 62_000) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 800)
@Composable
private fun PlayerDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { PlayerContent(previewState, positionMs = 62_000) }
}
