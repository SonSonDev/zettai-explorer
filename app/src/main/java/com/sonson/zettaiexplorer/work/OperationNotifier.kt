package com.sonson.zettaiexplorer.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.PasteOutcome
import com.sonson.zettaiexplorer.data.files.Progress
import java.util.UUID

private const val ChannelId = "operations"
private const val ProgressNotificationId = 1001
private const val DoneNotificationId = 1002
private const val VideoProgressNotificationId = 1003
private const val VideoDoneNotificationId = 1004

/** Progress and completion notifications of a background paste. Posting is silently dropped without the permission. */
class OperationNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(ChannelId, context.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW),
        )
    }

    /** The ongoing notification, with a Cancel action wired to WorkManager. [progress] null = not started yet. */
    fun foreground(workId: UUID, mode: ClipboardMode, progress: Progress?): ForegroundInfo {
        val title = context.getString(if (mode == ClipboardMode.Cut) R.string.notif_title_move else R.string.notif_title_copy)
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, context.getString(R.string.action_cancel), cancel)
        if (progress != null) {
            builder.setContentText(context.getString(R.string.notif_progress, progress.done.coerceAtMost(progress.total), progress.total, progress.current))
            builder.setProgress(progress.total, progress.done.coerceAtMost(progress.total), false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return ForegroundInfo(ProgressNotificationId, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    /** The ongoing notification of a video export, with a Cancel action. [percent] null = not started yet. */
    fun videoForeground(workId: UUID, name: String, percent: Int?): ForegroundInfo {
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.notif_video_title))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, context.getString(R.string.action_cancel), cancel)
        if (name.isNotEmpty()) builder.setContentText(name)
        if (percent != null) builder.setProgress(100, percent.coerceIn(0, 100), false) else builder.setProgress(0, 0, true)
        return ForegroundInfo(VideoProgressNotificationId, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    fun updateVideoProgress(workId: UUID, name: String, percent: Int) {
        manager.notify(VideoProgressNotificationId, videoForeground(workId, name, percent).notification)
    }

    /** The result of a video export, left in the shade; [name] null means it failed. */
    fun videoFinished(name: String?, replaced: Boolean) {
        val text = when {
            name == null -> context.getString(R.string.notif_video_failed)
            replaced -> context.getString(R.string.notif_video_replaced, name)
            else -> context.getString(R.string.notif_video_saved, name)
        }
        val notification: Notification = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.notif_video_title))
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify(VideoDoneNotificationId, notification)
    }

    /** Refreshes the ongoing notification in place (same id as the foreground one). */
    fun updateProgress(workId: UUID, mode: ClipboardMode, progress: Progress) {
        manager.notify(ProgressNotificationId, foreground(workId, mode, progress).notification)
    }

    /** Result notification, left in the shade after the foreground one disappears. Cancelled runs post nothing. */
    fun finished(outcome: PasteOutcome) {
        val result = (outcome as? PasteOutcome.Finished)?.result ?: return
        val text = if (result.failures.isEmpty()) {
            context.getString(R.string.paste_done, result.done, result.skipped)
        } else {
            context.getString(R.string.paste_failed, result.done, result.skipped, result.failures.size)
        }
        val notification: Notification = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.notif_done_title))
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        manager.notify(DoneNotificationId, notification)
    }
}
