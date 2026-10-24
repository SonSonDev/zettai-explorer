package com.sonson.zettaiexplorer.ui.viewer.video

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.formatDuration
import kotlinx.coroutines.delay
import java.io.File

private const val PositionRefreshMillis = 250L

/**
 * Full-screen video player (Media3 ExoPlayer). Tap the picture to show or hide the controls. The position survives
 * rotation; playback pauses when the app leaves the foreground and the player is released when the screen closes.
 *
 * `PlayerSurface` is still marked `@UnstableApi` in Media3 1.11.1, hence the opt-in (limited to this screen).
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoViewerScreen(path: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var savedPosition by rememberSaveable { mutableLongStateOf(0L) }
    var playWhenReady by rememberSaveable { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }

    val player = remember(path) {
        ExoPlayer.Builder(context)
            // Pause when another app takes audio focus (call, music).
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(File(path).toUri()))
                seekTo(savedPosition)
                this.playWhenReady = playWhenReady
                prepare()
            }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(savedPosition) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var chromeVisible by remember { mutableStateOf(true) }
    var aspectRatio by remember { mutableFloatStateOf(16f / 9f) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            savedPosition = player.currentPosition
            playWhenReady = player.playWhenReady
            player.removeListener(listener)
            player.release()
        }
    }

    // Pause in the background; the user resumes explicitly.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.pause() }

    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            positionMs = player.currentPosition
            delay(PositionRefreshMillis)
        }
        positionMs = player.currentPosition
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { chromeVisible = !chromeVisible },
    ) {
        // PlayerSurface stretches to whatever size it is given, so give it the video's own aspect ratio.
        PlayerSurface(
            player = player,
            surfaceType = SURFACE_TYPE_SURFACE_VIEW,
            modifier = Modifier.align(Alignment.Center).aspectRatio(aspectRatio),
        )
        if (failed) {
            Text(
                text = stringResource(R.string.error_video),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }
        if (chromeVisible || failed) {
            TopBar(name = File(path).name, onBack = onBack, modifier = Modifier.align(Alignment.TopCenter))
        }
        if (chromeVisible && !failed) {
            Controls(
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                onSeek = { target ->
                    positionMs = target
                    player.seekTo(target)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun TopBar(name: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .statusBarsPadding()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_up),
                tint = Color.White,
            )
        }
        Text(
            text = name,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp),
        )
    }
}

@Composable
private fun Controls(
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(48.dp)) {
                // material-icons-core has no pause icon, so it is drawn as two bars.
                if (isPlaying) {
                    val pauseLabel = stringResource(R.string.video_pause)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.semantics { contentDescription = pauseLabel },
                    ) {
                        repeat(2) { Box(Modifier.size(width = 5.dp, height = 18.dp).background(Color.White)) }
                    }
                } else {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.video_play),
                        tint = Color.White,
                    )
                }
            }
            Text(formatDuration(positionMs), color = Color.White, modifier = Modifier.padding(horizontal = 4.dp))
            Slider(
                value = if (durationMs > 0) positionMs.coerceIn(0L, durationMs).toFloat() else 0f,
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.weight(1f),
            )
            Text(formatDuration(durationMs), color = Color.White, modifier = Modifier.padding(start = 4.dp, end = 8.dp))
        }
    }
}
