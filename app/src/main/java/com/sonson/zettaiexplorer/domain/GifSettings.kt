package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.roundToInt

/** A GIF holds every frame whole, so its size grows with its length: past this many frames the editor asks for a shorter part. */
const val MaxGifFrames = 300

val GifFpsChoices = listOf(8, 10, 15)

/** The longer side of the GIF's picture, in pixels. */
val GifSideChoices = listOf(320, 480, 640)

const val DefaultGifFps = 10
const val DefaultGifSide = 480

/** How many frames a part lasting [clipMs] makes at [fps]; at least one. */
fun gifFrameCount(clipMs: Long, fps: Int): Int = max(1, (clipMs * fps / 1000.0).roundToInt())

/** The longest part, in milliseconds, that still fits in [MaxGifFrames] at [fps]. */
fun gifMaxClipMillis(fps: Int): Long = MaxGifFrames * 1000L / fps

fun gifFits(clipMs: Long, fps: Int): Boolean = gifFrameCount(clipMs, fps) <= MaxGifFrames

/** How long each frame stays on screen, in hundredths of a second (browsers show anything under 2 as slow, so never less). */
fun gifDelayCentiseconds(fps: Int): Int = max(2, (100f / fps).roundToInt())

/** The GIF's picture: the video's shape with its longer side cut to [side] (never enlarged), even like a video's. */
fun gifOutputSize(source: PixelSize, side: Int): PixelSize = videoOutputSize(source, ResizeSpec.LongSide(side))

/** A GIF made from a video keeps its base name and takes ".gif". */
fun gifFileName(original: String): String {
    val dot = original.lastIndexOf('.')
    val base = if (dot > 0) original.substring(0, dot) else original
    return "$base.gif"
}
