package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** The speeds the editor offers, slowest first. */
val VideoSpeedChoices = listOf(0.5f, 0.75f, 1f, 1.5f, 2f, 4f)

/** The shortest clip the editor lets the trim handles leave: closer than this and the two would cross. */
const val MinClipMillis = 500L

/**
 * What the video editor changes: the part kept ([startMs] to [endMs], null meaning "to the end"), the sound, the size, and the [speed] it plays
 * at (1 is as filmed, 2 twice as fast, 0.5 half as fast). Times are in milliseconds of the source video.
 */
data class VideoEdit(
    val startMs: Long = 0L,
    val endMs: Long? = null,
    val muted: Boolean = false,
    val resize: ResizeSpec = ResizeSpec.Original,
    val speed: Float = 1f,
    /** The part of the picture kept, as fractions of its width and height. */
    val crop: CropRect = CropRect.Full,
) {
    fun endOf(durationMs: Long): Long = min(endMs ?: durationMs, durationMs)

    /** How long the kept part lasts. */
    fun clipLength(durationMs: Long): Long = max(0L, endOf(durationMs) - startMs)

    /** How long the exported video lasts: the part kept, shortened by a faster speed and stretched by a slower one. */
    fun outputLength(durationMs: Long): Long = (clipLength(durationMs) / speed).roundToLong()

    /** Nothing changed: exporting would only copy the video. */
    fun isUntouched(durationMs: Long): Boolean =
        startMs <= 0L && endOf(durationMs) >= durationMs && !muted && resize == ResizeSpec.Original && speed == 1f && crop == CropRect.Full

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
fun videoOutputSize(source: PixelSize, resize: ResizeSpec, crop: CropRect = CropRect.Full): PixelSize {
    val kept = PixelSize(max(1, (source.width * crop.width).roundToInt()), max(1, (source.height * crop.height).roundToInt()))
    val scale = when (resize) {
        ResizeSpec.Original -> 1f
        is ResizeSpec.Percent -> (resize.percent / 100f).coerceIn(0f, 1f)
        is ResizeSpec.LongSide -> min(1f, resize.pixels.toFloat() / max(kept.width, kept.height))
    }
    fun even(value: Float) = max(2, (value.roundToInt() / 2) * 2)
    return if (scale >= 1f) PixelSize(even(kept.width.toFloat()), even(kept.height.toFloat())) else PixelSize(even(kept.width * scale), even(kept.height * scale))
}

/** A crop as Media3's `Crop` effect wants it: each side from -1 to 1 across the picture, vertical going up (so the top is 1). */
data class NdcCrop(val left: Float, val right: Float, val bottom: Float, val top: Float)

fun cropToNdc(crop: CropRect): NdcCrop = NdcCrop(2f * crop.left - 1f, 2f * crop.right - 1f, 1f - 2f * crop.bottom, 1f - 2f * crop.top)

/** The exported video is always MP4 (H.264 and AAC): the name keeps its base and takes ".mp4". */
fun videoEditedFileName(original: String): String {
    val dot = original.lastIndexOf('.')
    val base = if (dot > 0) original.substring(0, dot) else original
    return "$base.mp4"
}
