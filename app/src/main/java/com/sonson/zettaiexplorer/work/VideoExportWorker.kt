package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.video.ExportOutcome
import com.sonson.zettaiexplorer.data.video.FinalizeOutcome
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.domain.CropRect
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

internal const val KeySource = "source"
internal const val KeyStartMs = "startMs"
internal const val KeyEndMs = "endMs"
internal const val KeyMuted = "muted"
internal const val KeyHeight = "height"
internal const val KeyReplace = "replace"
internal const val KeyGifFps = "gifFps"
internal const val KeyGifSide = "gifSide"
internal const val KeySpeed = "speed"
internal const val KeyWidth = "width"
internal const val KeyCropLeft = "cropLeft"
internal const val KeyCropTop = "cropTop"
internal const val KeyCropRight = "cropRight"
internal const val KeyCropBottom = "cropBottom"

/**
 * Exports one edited video in a foreground service with a progress notification, then puts the result next to the original (or in its place).
 * The logic is in `VideoExporter` and `VideoExportFinalizer`; this is glue. The video is written under a hidden ".part" name first, so no
 * one ever sees half of one, and the partial file is deleted if the export fails or is cancelled.
 */
class VideoExportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as ZettaiExplorerApp).container

    override suspend fun getForegroundInfo(): ForegroundInfo = OperationNotifier(applicationContext).videoForeground(id, "", null)

    override suspend fun doWork(): Result {
        val source = inputData.getString(KeySource) ?: return Result.failure()
        val job = VideoExportJob(
            source = source,
            startMs = inputData.getLong(KeyStartMs, 0L),
            endMs = inputData.getLong(KeyEndMs, -1L).takeIf { it >= 0L },
            muted = inputData.getBoolean(KeyMuted, false),
            height = inputData.getInt(KeyHeight, 0).takeIf { it > 0 },
            replace = inputData.getBoolean(KeyReplace, false),
            gifFps = inputData.getInt(KeyGifFps, 0),
            gifSide = inputData.getInt(KeyGifSide, 0),
            speed = inputData.getFloat(KeySpeed, 1f),
            width = inputData.getInt(KeyWidth, 0).takeIf { it > 0 },
            crop = CropRect(
                inputData.getFloat(KeyCropLeft, 0f), inputData.getFloat(KeyCropTop, 0f),
                inputData.getFloat(KeyCropRight, 1f), inputData.getFloat(KeyCropBottom, 1f),
            ),
        )
        val name = File(source).name
        val notifier = OperationNotifier(applicationContext)
        setForeground(notifier.videoForeground(id, name, null))
        val part = File(File(source).parentFile, ".$name.${id}.part")
        var lastUpdate = 0L
        try {
            val export = if (job.isGif) container.gifExporter::export else container.videoExporter::export
            val outcome = export(job, part) { percent ->
                val now = System.currentTimeMillis()
                if (now - lastUpdate >= NotificationThrottleMillis) {
                    lastUpdate = now
                    notifier.updateVideoProgress(id, name, percent)
                }
            }
            when (outcome) {
                is ExportOutcome.Failed -> {
                    part.delete()
                    notifier.videoFinished(null, replaced = false)
                }
                ExportOutcome.Success -> when (val result = container.videoFinalizer.finish(job, part)) {
                    is FinalizeOutcome.Saved -> notifier.videoFinished(result.name, result.replaced)
                    FinalizeOutcome.Failed -> notifier.videoFinished(null, replaced = false)
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { part.delete() }
            throw e
        }
        return Result.success()
    }

    private companion object {
        const val NotificationThrottleMillis = 500L
    }
}
