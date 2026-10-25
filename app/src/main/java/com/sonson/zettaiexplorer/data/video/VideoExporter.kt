package com.sonson.zettaiexplorer.data.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SpeedChangingAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.cropToNdc
import java.io.File

sealed interface ExportOutcome {
    data object Success : ExportOutcome
    data class Failed(val reason: String) : ExportOutcome
}

/**
 * Writes a [VideoExportJob]'s video to a file with Media3 Transformer (trim, sound off, scaled). Transformer wants one thread with a looper for
 * all its calls, so everything here runs on the main thread; the encoding itself happens on the codec's own threads. Cancelling the coroutine
 * stops the export (the caller deletes the partial file).
 *
 * `Transformer` and its effects are still marked `@UnstableApi` in Media3 1.11.1, hence the opt-in (limited to the video export).
 */
@OptIn(UnstableApi::class)
class VideoExporter(private val context: Context) {
    suspend fun export(job: VideoExportJob, target: File, onProgress: (Int) -> Unit): ExportOutcome = withContext(Dispatchers.Main) {
        coroutineScope {
            val done = CompletableDeferred<ExportOutcome>()
            val clip = MediaItem.ClippingConfiguration.Builder().setStartPositionMs(job.startMs).apply {
                job.endMs?.let { setEndPositionMs(it) }
            }.build()
            val item = MediaItem.Builder().setUri(File(job.source).toUri()).setClippingConfiguration(clip).build()
            // The speed is applied to the picture and, unless the sound is removed, to the sound too (its pitch is kept).
            val faster = job.speed != 1f
            val speedProvider = ConstantSpeed(job.speed)
            val videoEffects = buildList<Effect> {
                if (faster) add(SpeedChangeEffect(speedProvider))
                if (job.crop != CropRect.Full) {
                    val bounds = cropToNdc(job.crop)
                    add(Crop(bounds.left, bounds.right, bounds.bottom, bounds.top))
                }
                val width = job.width
                val height = job.height
                // The picture's exact size, so that a crop that falls on an odd number of pixels still gives sizes the encoder accepts.
                if (width != null && height != null) add(Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT))
                else if (height != null) add(Presentation.createForHeight(height))
            }
            val audioProcessors = if (faster && !job.muted) listOf<AudioProcessor>(SpeedChangingAudioProcessor(speedProvider)) else emptyList()
            val edited = EditedMediaItem.Builder(item).setRemoveAudio(job.muted).setEffects(Effects(audioProcessors, videoEffects)).build()
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        done.complete(ExportOutcome.Success)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        done.complete(ExportOutcome.Failed(exportException.message ?: exportException.errorCodeName))
                    }
                })
                .build()
            transformer.start(edited, target.path)
            val holder = ProgressHolder()
            val polling = launch {
                while (isActive) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(holder.progress)
                    delay(ProgressRefreshMillis)
                }
            }
            try {
                done.await()
            } finally {
                polling.cancel()
                if (!done.isCompleted) transformer.cancel()
            }
        }
    }

    /** The same speed from start to end. */
    private class ConstantSpeed(private val speed: Float) : SpeedProvider {
        override fun getSpeed(timeUs: Long): Float = speed

        override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
    }

    private companion object {
        const val ProgressRefreshMillis = 500L
    }
}
