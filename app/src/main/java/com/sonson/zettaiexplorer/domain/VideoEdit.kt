package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The shortest clip the editor lets the trim handles leave: closer than this and the two would cross. */
const val MinClipMillis = 500L

/**
 * What the video editor changes: the part kept ([startMs] to [endMs], null meaning "to the end"), the sound, and the size. Times are in
 * milliseconds of the source video.
 */
data class VideoEdit(
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val muted: Boolean = false,
    val resize: ResizeSpec = ResizeSpec.Original,
) {
    fun endOf(durationMs: Long): Long = min(endMs ?: durationMs, durationMs)

    /** How long the kept part lasts. */
    fun clipLength(durationMs: Long): Long = max(0L, endOf(durationMs) - startMs)

    /** Nothing changed: exporting would only copy the video. */
    fun isUntouched(durationMs: Long): Boolean = startMs <= 0L && endOf(durationMs) >= durationMs && !muted && resize == ResizeSpec.Original

    /**
     * The trim moved to [start] and [end], held inside the video and at least [MinClipMillis] long (the handle that was not moved gives way
     * last, so the one in the finger stops at the other). An end at the very end is stored as null.
     */
    fun trimmedTo(start: Long, end: Long, durationMs: Long): VideoEdit {
        val room = max(durationMs, MinClipMillis)
        val newStart = start.coerceIn(0L, room - MinClipMillis)
        val newEnd = end.coerceIn(newStart + MinClipMillis, room)
        return copy(startMs = newStart, endMs = newEnd.takeIf { it < durationMs })
    }
}

/**
 * The size of the exported picture: the source scaled by [resize] (never enlarged), each side rounded down to an even number because
 * the usual video encoders refuse odd sizes.
 */
fun videoOutputSize(source: PixelSize, resize: ResizeSpec): PixelSize {
    val scale = when (resize) {
        ResizeSpec.Original -> 1f
        is ResizeSpec.Percent -> (resize.percent / 100f).coerceIn(0f, 1f)
        is ResizeSpec.LongSide -> min(1f, resize.pixels.toFloat() / max(source.width, source.height))
    }
    fun even(value: Float) = max(2, (value.roundToInt() / 2) * 2)
    return if (scale >= 1f) PixelSize(even(source.width.toFloat()), even(source.height.toFloat())) else PixelSize(even(source.width * scale), even(source.height * scale))
}

/** The exported video is always MP4 (H.264 and AAC): the name keeps its base and takes ".mp4". */
fun videoEditedFileName(original: String): String {
    val dot = original.lastIndexOf('.')
    val base = if (dot > 0) original.substring(0, dot) else original
    return "$base.mp4"
}
