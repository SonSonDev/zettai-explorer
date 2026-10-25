package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.data.video.VideoExportStarter

/** Hands a [VideoExportJob] to WorkManager: it goes on when the editor is closed, with a notification to follow and to cancel it. */
class WorkVideoExporter(context: Context) : VideoExportStarter {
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
        // Appended, never merged: two exports of two videos both run, one after the other.
        workManager.enqueue(request)
    }
}
