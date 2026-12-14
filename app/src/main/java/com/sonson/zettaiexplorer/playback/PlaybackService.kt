package com.sonson.zettaiexplorer.playback

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.AppLink
import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.sonson.zettaiexplorer.MainActivity

/**
 * Owns the audio player so the music goes on when the screen is off or the app is left (a foreground service with a media notification,
 * like a long-running worker in the web world). The screens never touch the player directly: they talk to it through [PlayerController].
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            // Pauses when another app takes the audio focus (a call) and when the headphones are unplugged.
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(AppLink.ExtraTarget, AppLink.Player.target),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val close = CommandButton.Builder(CommandButton.ICON_STOP)
            .setSessionCommand(CloseCommand)
            .setDisplayName(getString(R.string.player_notification_close))
            .build()
        session = MediaSession.Builder(this, LoopingNextPlayer(player))
            .setSessionActivity(open)
            .setMediaButtonPreferences(listOf(close))
            .setCallback(callback)
            .build()
    }

    /** Lets the notification offer "close": the same as the player's cross, the music stops and the queue is emptied. */
    private val callback = object : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(CloseCommand).build(),
                )
                .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand != CloseCommand) return super.onCustomCommand(session, controller, customCommand, args)
            session.player.stop()
            session.player.clearMediaItems()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    // Swiping the app away from the recents keeps the music going; with nothing playing the service has no reason to stay.
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

private val CloseCommand = SessionCommand("close", Bundle.EMPTY)
