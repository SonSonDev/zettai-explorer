package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sonson.zettaiexplorer.data.video.ExportKind
import com.sonson.zettaiexplorer.data.video.ExportStore
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import java.util.UUID

/**
 * Hands a [VideoExportJob] to WorkManager: it goes on when the editor is closed, with a notification to follow and to cancel it, and a line in
 * the list of exports from the moment it is asked for.
 */
class WorkVideoExporter(context: Context, private val store: ExportStore) : VideoExportStarter {
    private val workManager = WorkManager.getInstance(context)

    override fun start(job: VideoExportJob) {
        val request = OneTimeWorkRequestBuilder<VideoExportWorker>()
            .setInputData(
                workDataOf(
                    KeySource to job.source,
                    KeyStartMs to job.startMs,
                    KeyEndMs to (job.endMs ?: -1L),
                    KeyMuted to job.muted,
                    KeyHeight to (job.height ?: 0),
                    KeyReplace to job.replace,
                    KeyGifFps to job.gifFps,
                    KeyGifSide to job.gifSide,
                    KeySpeed to job.speed,
                    KeyWidth to (job.width ?: 0),
                    KeyCropLeft to job.crop.left,
                    KeyCropTop to job.crop.top,
                    KeyCropRight to job.crop.right,
                    KeyCropBottom to job.crop.bottom,
                ),
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        store.queued(request.id.toString(), if (job.isGif) ExportKind.Gif else ExportKind.Video, job.source)
        // Each work runs on its own; the worker waits its turn on a lock, so only one video is made at a time.
        workManager.enqueue(request)
    }

    override fun cancel(id: String) {
        workManager.cancelWorkById(UUID.fromString(id))
        // A work that never started cannot report that it was stopped.
        store.cancelled(id)
    }
}
