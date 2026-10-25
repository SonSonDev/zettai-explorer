package com.sonson.zettaiexplorer.data.video

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/** Takes one picture out of a video; the platform one is [FrameGrabber], a test puts a fake in its place. */
interface FrameGrabbing {
    /** Writes the picture of [video] nearest to [positionMs] to [target] as a JPEG. False when nothing could be read or written. */
    suspend fun grab(video: File, positionMs: Long, target: File): Boolean
}

/** [FrameGrabbing] with `MediaMetadataRetriever`: the picture is at the video's full size and already turned the way the video is shown. */
class FrameGrabber(private val io: CoroutineDispatcher) : FrameGrabbing {
    override suspend fun grab(video: File, positionMs: Long, target: File): Boolean = withContext(io) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.path)
            val frame = retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST) ?: return@withContext false
            try {
                target.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, JpegQuality, it) }
            } finally {
                frame.recycle()
            }
            true
        } catch (_: Exception) {
            target.delete()
            false
        } finally {
            retriever.release()
        }
    }

    private companion object {
        const val JpegQuality = 95
    }
}
