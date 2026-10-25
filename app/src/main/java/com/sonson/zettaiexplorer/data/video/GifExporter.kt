package com.sonson.zettaiexplorer.data.video

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.sonson.zettaiexplorer.domain.PixelSize
import com.sonson.zettaiexplorer.domain.gifDelayCentiseconds
import com.sonson.zettaiexplorer.domain.gifFrameCount
import com.sonson.zettaiexplorer.domain.gifOutputSize
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Turns the kept part of a video into an animated GIF: one picture every 1/fps second, taken with `MediaMetadataRetriever` already at the
 * GIF's size, handed to [GifEncoder] one at a time (so only one frame is in memory). Cancelling the coroutine stops between two frames
 * (the caller deletes the partial file).
 */
class GifExporter(private val io: CoroutineDispatcher) {
    suspend fun export(job: VideoExportJob, target: File, onProgress: (Int) -> Unit): ExportOutcome = withContext(io) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(job.source)
            fun number(key: Int) = retriever.extractMetadata(key)?.toLongOrNull()
            val duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: return@withContext ExportOutcome.Failed("no duration")
            val turned = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) in setOf(90L, 270L)
            val rawWidth = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: return@withContext ExportOutcome.Failed("no size")
            val rawHeight = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: return@withContext ExportOutcome.Failed("no size")
            val size = gifOutputSize(if (turned) PixelSize(rawHeight, rawWidth) else PixelSize(rawWidth, rawHeight), job.gifSide)

            val end = minOf(job.endMs ?: duration, duration)
            val frames = gifFrameCount(end - job.startMs, job.gifFps)
            val pixels = IntArray(size.width * size.height)
            target.outputStream().buffered().use { stream ->
                val encoder = GifEncoder(stream, size.width, size.height, gifDelayCentiseconds(job.gifFps))
                var previous: Bitmap? = null
                for (i in 0 until frames) {
                    ensureActive()
                    val timeMs = minOf(job.startMs + i * 1000L / job.gifFps, end)
                    // A frame the platform cannot give is shown as the one before it, rather than failing a long export.
                    val picture = retriever.getScaledFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST, size.width, size.height) ?: previous
                        ?: return@withContext ExportOutcome.Failed("no frame at $timeMs ms")
                    val fitted = if (picture.width == size.width && picture.height == size.height) picture else Bitmap.createScaledBitmap(picture, size.width, size.height, true)
                    fitted.getPixels(pixels, 0, size.width, 0, 0, size.width, size.height)
                    encoder.addFrame(pixels)
                    if (previous !== fitted) previous?.recycle()
                    previous = fitted
                    onProgress((i + 1) * 100 / frames)
                }
                previous?.recycle()
                encoder.finish()
            }
            ExportOutcome.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            ExportOutcome.Failed(e.message ?: "write failed")
        } catch (e: RuntimeException) {
            ExportOutcome.Failed(e.message ?: "decode failed")
        } finally {
            retriever.release()
        }
    }
}
