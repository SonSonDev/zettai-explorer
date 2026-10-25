package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.video.ExportOutcome
import com.sonson.zettaiexplorer.data.video.FinalizeOutcome
import com.sonson.zettaiexplorer.data.video.ExportKind
import com.sonson.zettaiexplorer.data.video.VideoExportJob
import com.sonson.zettaiexplorer.domain.CropRect
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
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
 * The logic is in `VideoExporter` and `VideoExportFinalizer`; this is glue, plus the line of the list of exports, which it keeps up to
 * date. The video is written under a hidden ".part" name first, so no one ever sees half of one, and the partial file is deleted if the export
 * fails or is cancelled. Works wait for each other on a lock: one video is made at a time (two encoders at once are too much for a phone).
 */
class VideoExportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as ZettaiExplorerApp).container

    override suspend fun getForegroundInfo(): ForegroundInfo =
        OperationNotifier(applicationContext).videoForeground(id, "", null, ExportKind.Video)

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
        val kind = if (job.isGif) ExportKind.Gif else ExportKind.Video
        val workId = id.toString()
        val store = container.exportStore
        val notifier = OperationNotifier(applicationContext)
        val name = File(source).name
        val part = File(File(source).parentFile, ".$name.$id.part")
        // A work started again after the process was killed reports itself again; one already in the list keeps its place.
        store.queued(workId, kind, source)
        try {
            container.exportLock.withLock {
                store.running(workId, kind, source)
                setForeground(notifier.videoForeground(id, name, null, kind))
                var lastUpdate = 0L
                val export = if (job.isGif) container.gifExporter::export else container.videoExporter::export
                when (val outcome = export(job, part) { percent ->
                    store.progress(workId, percent)
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate >= NotificationThrottleMillis) {
                        lastUpdate = now
                        notifier.updateVideoProgress(id, name, percent, kind)
                    }
                }) {
                    is ExportOutcome.Failed -> failed(store, notifier, workId, kind, part, outcome.reason)
                    ExportOutcome.Success -> when (val result = container.videoFinalizer.finish(job, part)) {
                        is FinalizeOutcome.Saved -> {
                            val output = File(File(source).parentFile, result.name).path
                            store.done(workId, output, result.replaced)
                            notifier.videoFinished(id, kind, output, result.replaced)
                        }
                        FinalizeOutcome.Failed -> failed(store, notifier, workId, kind, part, null)
                    }
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                part.delete()
                store.cancelled(workId)
            }
            throw e
        } catch (e: Exception) {
            failed(store, notifier, workId, kind, part, e.message)
        }
        return Result.success()
    }

    private fun failed(
        store: com.sonson.zettaiexplorer.data.video.ExportStore,
        notifier: OperationNotifier,
        workId: String,
        kind: ExportKind,
        part: File,
        reason: String?,
    ) {
        part.delete()
        store.failed(workId, reason)
        notifier.videoFinished(id, kind, null, false)
    }

    private companion object {
        const val NotificationThrottleMillis = 500L
    }
}
