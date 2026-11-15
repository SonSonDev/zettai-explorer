package com.sonson.zettaiexplorer.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import com.sonson.zettaiexplorer.MainActivity
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveResult
import com.sonson.zettaiexplorer.data.video.ExportKind
import com.sonson.zettaiexplorer.ui.archive.archiveMessage
import com.sonson.zettaiexplorer.ui.AppLink
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.PasteOutcome
import com.sonson.zettaiexplorer.data.files.Progress
import java.io.File
import java.util.UUID

private const val ChannelId = "operations"
private const val ProgressNotificationId = 1001
private const val DoneNotificationId = 1002
private const val ArchiveProgressNotificationId = 1003
private const val ArchiveDoneNotificationId = 1004
private const val VideoNotificationBase = 20_000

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

    /**
     * The ongoing notification of a video export or a GIF, with a gauge (a moving bar until a percentage is known, then the bar and "37 %"), a Cancel
     * action, and a tap that opens the list of exports. [percent] null = no percentage yet.
     */
    fun videoForeground(workId: UUID, name: String, percent: Int?, kind: ExportKind): ForegroundInfo {
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(if (kind == ExportKind.Gif) R.string.notif_gif_title else R.string.notif_video_title))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open(AppLink.Exports, workId, 0))
            .addAction(0, context.getString(R.string.action_cancel), cancel)
        if (name.isNotEmpty()) builder.setContentText(name)
        if (percent != null) {
            builder.setProgress(100, percent.coerceIn(0, 100), false)
            builder.setSubText(context.getString(R.string.notif_percent, percent.coerceIn(0, 100)))
        } else {
            builder.setProgress(0, 0, true)
        }
        return ForegroundInfo(progressId(workId), builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    fun updateVideoProgress(workId: UUID, name: String, percent: Int, kind: ExportKind) {
        manager.notify(progressId(workId), videoForeground(workId, name, percent, kind).notification)
    }

    /**
     * The result of a export, left in the shade: a tap opens the file in the viewer, "Show the folder" opens its folder. [output] null
     * means it failed, and a tap then opens the list. Each export has its own notification, so several results can wait there.
     */
    fun videoFinished(workId: UUID, kind: ExportKind, output: String?, replaced: Boolean) {
        val title = context.getString(if (kind == ExportKind.Gif) R.string.notif_gif_title else R.string.notif_video_title)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setAutoCancel(true)
        if (output == null) {
            builder.setContentText(context.getString(R.string.notif_video_failed))
            builder.setContentIntent(open(AppLink.Exports, workId, 1))
        } else {
            val name = File(output).name
            builder.setContentText(context.getString(if (replaced) R.string.notif_video_replaced else R.string.notif_video_saved, name))
            builder.setContentIntent(open(AppLink.OpenFile(output), workId, 2))
            builder.addAction(0, context.getString(R.string.notif_show_folder), open(AppLink.OpenFolder(File(output).parent.orEmpty()), workId, 3))
        }
        manager.notify(doneId(workId), builder.build())
    }

    /** A tap that brings the app to the front and sends it to [link]. */
    private fun open(link: AppLink, workId: UUID, slot: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(AppLink.ExtraTarget, link.target)
            .putExtra(AppLink.ExtraPath, link.argument)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, workId.hashCode() * 4 + slot, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun progressId(workId: UUID) = VideoNotificationBase + (workId.hashCode() and 0xFFFF)

    private fun doneId(workId: UUID) = VideoNotificationBase + 0x10000 + (workId.hashCode() and 0xFFFF)

    /** The ongoing notification of an extraction or a zip, with a Cancel action. [progress] null = not started yet. */
    fun archiveForeground(workId: UUID, kind: ArchiveKind, progress: Progress?): ForegroundInfo {
        val title = context.getString(archiveTitle(kind))
        val cancel = WorkManager.getInstance(context).createCancelPendingIntent(workId)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, context.getString(R.string.action_cancel), cancel)
        if (progress != null && progress.total > 0) {
            val done = progress.done.coerceAtMost(progress.total)
            builder.setContentText(context.getString(R.string.notif_progress, done, progress.total, progress.current))
            builder.setProgress(progress.total, done, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return ForegroundInfo(ArchiveProgressNotificationId, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    private fun archiveTitle(kind: ArchiveKind): Int = when (kind) {
        ArchiveKind.Zip -> R.string.notif_archive_zip
        ArchiveKind.Extract -> R.string.notif_archive_extract
        ArchiveKind.Images -> R.string.notif_archive_images
    }

    fun updateArchiveProgress(workId: UUID, kind: ArchiveKind, progress: Progress) {
        manager.notify(ArchiveProgressNotificationId, archiveForeground(workId, kind, progress).notification)
    }

    /** The result of an archive job, left in the shade: a tap opens the folder holding the new folder or zip (nothing to open when nothing was made). */
    fun archiveFinished(result: ArchiveResult) {
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(archiveTitle(result.kind)))
            .setContentText(archiveMessage(context, result))
            .setAutoCancel(true)
        result.output?.let { output ->
            val folder = if (result.kind == ArchiveKind.Extract) output else File(output).parent.orEmpty() // a zip or a picture copy: the folder holding it
            builder.setContentIntent(open(AppLink.OpenFolder(folder), UUID.nameUUIDFromBytes(output.toByteArray()), 0))
        }
        manager.notify(ArchiveDoneNotificationId, builder.build())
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
