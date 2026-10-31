package com.sonson.zettaiexplorer.data.video

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

/** Evenly spaced small pictures of a video, for the strip under the editor's trim handles; a test puts a fake in its place. */
interface VideoStrip {
    /** Emits the picture of each of [count] equal slices of [video] (at the middle of the slice), the slice's index with it, as each is ready. A slice that cannot be read is skipped. */
    fun frames(video: File, durationMs: Long, count: Int): Flow<Pair<Int, Bitmap>>
}

/**
 * [VideoStrip] with `MediaMetadataRetriever`: the exact picture of each slice, decoded at [HeightPx] high (a video with few key pictures would
 * otherwise give the same picture for every slice).
 */
class MediaVideoStrip(private val io: CoroutineDispatcher) : VideoStrip {
    override fun frames(video: File, durationMs: Long, count: Int): Flow<Pair<Int, Bitmap>> = flow {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.path)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 16
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 9
            val turned = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()?.let { it % 180 != 0 } ?: false
            val aspect = (if (turned) height.toFloat() / width else width.toFloat() / height).coerceIn(0.2f, 5f)
            val tileWidth = (HeightPx * aspect).toInt().coerceAtLeast(1)
            for (index in 0 until count) {
                val at = (durationMs * (2 * index + 1) / (2L * count)) * 1000L
                val frame = try {
                    retriever.getScaledFrameAtTime(at, MediaMetadataRetriever.OPTION_CLOSEST, tileWidth, HeightPx)
                } catch (_: RuntimeException) {
                    null
                } ?: continue
                emit(index to frame)
            }
        } catch (_: Exception) {
            // A video that cannot be read gives no strip; the handles still work.
        } finally {
            retriever.release()
        }
    }.flowOn(io)

    private companion object {
        const val HeightPx = 120
    }
}
