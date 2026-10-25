package com.sonson.zettaiexplorer.data.video

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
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
            val videoEffects = job.height?.let { listOf(Presentation.createForHeight(it)) }.orEmpty()
            val edited = EditedMediaItem.Builder(item).setRemoveAudio(job.muted).setEffects(Effects(emptyList(), videoEffects)).build()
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

    private companion object {
        const val ProgressRefreshMillis = 500L
    }
}
