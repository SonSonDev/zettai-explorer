package com.sonson.zettaiexplorer.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.sonson.zettaiexplorer.domain.AudioQueue
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.TrackInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** What the player screen and the mini-player show. The position is not here: it moves all the time, see [PlayerController.positionMs]. */
data class PlayerState(
    /** False until something was started, and again once the player was closed. */
    val active: Boolean = false,
    val playing: Boolean = false,
    /** The path of the track on screen, empty when nothing is queued. */
    val path: String = "",
    /** The tag's title, else the file name without its extension. */
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    /** The picture embedded in the file, if any. */
    val artwork: ByteArray? = null,
    val durationMs: Long = 0L,
    val index: Int = 0,
    val count: Int = 0,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    @Player.RepeatMode val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    /** The last track could not be played and there is no next one to go to. */
    val failed: Boolean = false,
)

/**
 * The app's side of the player service: connects to it, starts a queue, forwards the controls and turns the player's events into a
 * [PlayerState]. Everything here runs on the main thread (the screens call it, and the player reports there).
 */
class PlayerController(private val context: Context) {
    private val mutableState = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = mutableState.asStateFlow()

    private var controller: MediaController? = null
    private var connecting = false

    /** A queue asked for before the connection was ready; started as soon as it is. */
    private var pending: AudioQueue? = null
    private var pendingShuffle: Boolean? = null

    /** Connects to the service (starting it if needed). Called when the app opens, so a playing queue is found again after a rotation. */
    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val connected = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = connected
            connected.addListener(listener)
            refresh(connected)
            pending?.let { start(it, pendingShuffle) }
            pending = null
            pendingShuffle = null
        }, ContextCompat.getMainExecutor(context))
    }

    /** Starts [queue]. [shuffle] sets the shuffle mode for it; null keeps the mode the user last chose. */
    fun start(queue: AudioQueue, shuffle: Boolean? = null) {
        val player = controller
        if (player == null) {
            pending = queue
            pendingShuffle = shuffle
            connect()
            return
        }
        if (shuffle != null) player.shuffleModeEnabled = shuffle
        player.setMediaItems(queue.entries.map { mediaItem(it, queue.info[it.path]) }, queue.startIndex, 0L)
        player.prepare()
        player.play()
        refresh(player)
    }

    fun togglePlay() {
        val player = controller ?: return
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        if (player.isPlaying) player.pause() else player.play()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun next() {
        controller?.seekToNext()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    /** Off, then the whole queue, then the current track. */
    fun cycleRepeat() {
        val player = controller ?: return
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        val player = controller ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    /** Stops the music and empties the queue: the mini-player goes away. */
    fun close() {
        val player = controller ?: return
        player.stop()
        player.clearMediaItems()
        refresh(player)
    }

    /** Takes out of the queue the songs [leaving] says, when the vault closes: nothing of them may go on playing or showing. */
    fun removeIf(leaving: (String) -> Boolean) {
        if (pending?.entries?.any { leaving(it.path) } == true) pending = null
        val player = controller ?: return
        for (index in player.mediaItemCount - 1 downTo 0) {
            if (leaving(player.getMediaItemAt(index).mediaId)) player.removeMediaItem(index)
        }
        if (player.mediaItemCount == 0) player.stop()
        refresh(player)
    }

    /**
     * The file of [path] was rewritten (its tags changed, so its bytes moved): the queue entry is replaced by one that reads the new file
     * and shows [info], and the track on screen goes on from where it was.
     */
    fun trackRewritten(path: String, info: TrackInfo) {
        val player = controller ?: return
        for (index in 0 until player.mediaItemCount) {
            val old = player.getMediaItemAt(index)
            if (old.mediaId != path) continue
            val entry = FileEntry(path, File(path).name, FileType.Audio, 0L, 0L)
            if (index == player.currentMediaItemIndex) {
                val position = player.currentPosition
                val playWhenReady = player.playWhenReady
                player.replaceMediaItem(index, mediaItem(entry, info))
                player.seekTo(index, position)
                player.playWhenReady = playWhenReady
            } else {
                player.replaceMediaItem(index, mediaItem(entry, info))
            }
        }
        refresh(player)
    }

    /** Where the track is now; read by the screen that draws the seek bar (it asks while the track plays). */
    fun positionMs(): Long = controller?.currentPosition ?: 0L

    private fun mediaItem(entry: FileEntry, info: TrackInfo?): MediaItem =
        MediaItem.Builder()
            .setMediaId(entry.path)
            .setUri(File(entry.path).toUri())
            // Shown until the file's own tags are read, and kept when it has none: the library's title, else the file name.
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(info?.title?.takeIf { it.isNotEmpty() } ?: entry.name.substringBeforeLast('.'))
                    .setArtist(info?.artist?.takeIf { it.isNotEmpty() })
                    .setAlbumTitle(info?.album?.takeIf { it.isNotEmpty() })
                    .build(),
            )
            .build()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refresh(player)

        override fun onPlayerError(error: PlaybackException) {
            val player = controller ?: return
            // A track that cannot be played is skipped; the user only hears about it when it was the last one.
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
            } else {
                mutableState.value = mutableState.value.copy(playing = false, failed = true)
            }
        }
    }

    private fun refresh(player: Player) {
        val metadata = player.mediaMetadata
        val old = mutableState.value
        mutableState.value = PlayerState(
            active = player.mediaItemCount > 0,
            playing = player.isPlaying,
            path = player.currentMediaItem?.mediaId.orEmpty(),
            title = metadata.title?.toString().orEmpty(),
            artist = (metadata.artist ?: metadata.albumArtist)?.toString().orEmpty(),
            album = metadata.albumTitle?.toString().orEmpty(),
            artwork = metadata.artworkData,
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
            index = player.currentMediaItemIndex,
            count = player.mediaItemCount,
            hasPrevious = player.hasPreviousMediaItem(),
            // "Next" goes back to the first track after the last one (see [LoopingNextPlayer]).
            hasNext = player.mediaItemCount > 0,
            repeatMode = player.repeatMode,
            shuffle = player.shuffleModeEnabled,
            // An error stays shown until the user plays something else.
            failed = old.failed && player.playerError != null,
        )
    }
}
