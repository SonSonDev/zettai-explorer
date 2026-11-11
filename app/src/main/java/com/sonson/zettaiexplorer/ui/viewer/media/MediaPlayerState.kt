package com.sonson.zettaiexplorer.ui.viewer.media

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.sonson.zettaiexplorer.domain.HoldSpeed
import com.sonson.zettaiexplorer.domain.VideoFit
import kotlinx.coroutines.delay
import java.io.File

private const val PositionRefreshMillis = 250L

/**
 * The one video player of the media viewer, reused for every video the user swipes to, with what the controls need: playing or not,
 * position, duration, the picture's aspect ratio and whether it failed. Nothing is loaded until [play] is called.
 */
@Stable
class MediaPlayerState internal constructor(val player: ExoPlayer) {
    var isPlaying by mutableStateOf(false)
        internal set
    var positionMs by mutableLongStateOf(0L)
        internal set
    var durationMs by mutableLongStateOf(0L)
        internal set
    var aspectRatio by mutableFloatStateOf(16f / 9f)
        internal set
    var failed by mutableStateOf(false)
        internal set

    /** The speed the user chose (kept from one video to the next while the viewer is open). */
    var speed by mutableFloatStateOf(1f)
        internal set

    /** Whether a finger held on the picture is playing it faster than [speed] right now. */
    var boosting by mutableStateOf(false)
        internal set

    /** How the picture fills the screen; one choice for every video of the viewer. */
    var fit by mutableStateOf(VideoFit.Fit)

    /**
     * Whether the video was set to play when the screen stopped, null while the screen is started. Stopping pauses the player, and a
     * rotation stops the screen before it is torn down, so by then [Player.getPlayWhenReady] no longer says what the user was doing.
     */
    var playingWhenStopped: Boolean? = null
        internal set

    /** Loads the video at [path], from [startAtMs], and starts it if [autoplay]. */
    fun play(path: String, startAtMs: Long, autoplay: Boolean) {
        failed = false
        durationMs = 0L
        positionMs = startAtMs
        player.setMediaItem(MediaItem.fromUri(File(path).toUri()))
        player.seekTo(startAtMs)
        player.playWhenReady = autoplay
        player.prepare()
    }

    /** Empties the player (the page in front is an image). */
    fun clear() {
        player.stop()
        player.clearMediaItems()
        isPlaying = false
        failed = false
        boost(false)
        positionMs = 0L
        durationMs = 0L
    }

    fun setSpeed(value: Float) {
        speed = value
        if (!boosting) player.setPlaybackSpeed(value)
    }

    /** Plays at [HoldSpeed] while a finger is held on the picture, then goes back to the chosen speed. */
    fun boost(on: Boolean) {
        if (boosting == on) return
        boosting = on
        player.setPlaybackSpeed(if (on) HoldSpeed else speed)
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(targetMs: Long) {
        val limit = if (durationMs > 0) durationMs else Long.MAX_VALUE
        val clamped = targetMs.coerceIn(0L, limit)
        positionMs = clamped
        player.seekTo(clamped)
    }

    /** Moves by [deltaMs] (negative to go back), staying inside the video. */
    fun skip(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)
}

/** Creates the player once for the screen, keeps its state up to date, pauses it in the background and releases it on close. */
@Composable
fun rememberMediaPlayer(): MediaPlayerState {
    val context: Context = LocalContext.current
    val state = remember {
        MediaPlayerState(
            ExoPlayer.Builder(context)
                // Pause when another app takes audio focus (call, music).
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                    true,
                )
                .build(),
        )
    }
    DisposableEffect(state) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    state.aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                state.isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) state.durationMs = state.player.duration.coerceAtLeast(0L)
            }

            override fun onPlayerError(error: PlaybackException) {
                state.failed = true
            }
        }
        state.player.addListener(listener)
        onDispose {
            state.player.removeListener(listener)
            state.player.release()
        }
    }
    // Pause in the background; the user resumes explicitly.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        state.playingWhenStopped = state.player.playWhenReady
        state.player.pause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { state.playingWhenStopped = null }
    LaunchedEffect(state, state.isPlaying) {
        while (state.isPlaying) {
            state.positionMs = state.player.currentPosition
            delay(PositionRefreshMillis)
        }
        if (state.player.mediaItemCount > 0) state.positionMs = state.player.currentPosition
    }
    return state
}
