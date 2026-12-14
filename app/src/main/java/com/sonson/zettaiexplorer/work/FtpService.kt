package com.sonson.zettaiexplorer.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.sonson.zettaiexplorer.MainActivity
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.ftp.FtpState
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val ChannelId = "ftp"
private const val NotificationId = 1005
private const val ActionStop = "stop"
private const val ActionRestore = "restore"
private const val ExtraReadOnly = "readOnly"

/** Longer than any sitting; a safety net so the lock can never be held for good. */
private const val MaxAwakeMillis = 6 * 60 * 60 * 1000L

/**
 * Keeps the app alive while the FTP server runs, with a notification that stops it. A foreground service is the Android way to
 * say "this goes on while you do something else"; the server itself lives in the app's container.
 */
class FtpService : Service() {
    private val share get() = (application as ZettaiExplorerApp).container.ftpShare
    private val scope = MainScope()
    private var following: Job? = null
    private var awake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ActionStop) {
            scope.launch {
                share.stop()
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (intent?.action == ActionRestore) {
            val state = share.state.value
            if (state is FtpState.On) getSystemService(NotificationManager::class.java).notify(NotificationId, notification(state)) else stopSelf()
            return START_NOT_STICKY
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(ChannelId, getString(R.string.ftp_title), NotificationManager.IMPORTANCE_LOW),
        )
        startForeground(NotificationId, notification(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        // Transfers go on with the screen off.
        if (awake == null) {
            awake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zettai:ftp")
                .apply { acquire(MaxAwakeMillis) }
        }
        following?.cancel()
        following = scope.launch {
            share.start(intent?.getBooleanExtra(ExtraReadOnly, false) == true)
            share.state.collect { state ->
                when (state) {
                    is FtpState.On -> getSystemService(NotificationManager::class.java).notify(NotificationId, notification(state))
                    is FtpState.Off -> stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    /** The system limits how long such a service may run in a day. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        awake?.takeIf { it.isHeld }?.release()
        val app = application as ZettaiExplorerApp
        app.container.appScope.launch { app.container.ftpShare.stop() }
        super.onDestroy()
    }

    private fun notification(state: FtpState.On?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 0, Intent(this, FtpService::class.java).setAction(ActionStop), PendingIntent.FLAG_IMMUTABLE)
        // Since Android 14 even this notification can be swiped away: it is put back, so that a running server never goes unseen.
        val restore = PendingIntent.getService(this, 0, Intent(this, FtpService::class.java).setAction(ActionRestore), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, ChannelId)
            .setDeleteIntent(restore)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(getString(R.string.ftp_notification))
            // The address only: the password is shown in the app.
            .setContentText(state?.let { "ftp://${it.address}:${it.port}" })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.ftp_stop), stop)
            .build()
    }

    companion object {
        fun start(context: Context, readOnly: Boolean) {
            context.startForegroundService(Intent(context, FtpService::class.java).putExtra(ExtraReadOnly, readOnly))
        }
    }
}
