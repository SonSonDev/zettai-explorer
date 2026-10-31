package com.sonson.zettaiexplorer.domain

import kotlin.math.abs
import kotlin.math.roundToLong

/** What the trim bar is moving: the start of the part kept, the playhead, or the end of the part kept. */
enum class TrimTarget { Start, Position, End }

/** The length of one picture when the video's rate is unknown. */
private const val DefaultFps = 30f

/** How long one picture lasts at [fps] (the video's own rate, or 30 when it is not known), in milliseconds; never less than 1. */
fun frameStepMs(fps: Float?): Long = (1000f / (fps?.takeIf { it > 1f } ?: DefaultFps)).roundToLong().coerceAtLeast(1L)

/** Where [ms] of a video lasting [durationMs] falls on a bar [widthPx] wide. */
fun trimX(ms: Long, durationMs: Long, widthPx: Float): Float =
    if (durationMs <= 0L) 0f else (ms.coerceIn(0L, durationMs).toFloat() / durationMs) * widthPx

/** The time a finger at [x] points at on a bar [widthPx] wide, held inside the video. */
fun trimMs(x: Float, widthPx: Float, durationMs: Long): Long =
    if (widthPx <= 0f) 0L else ((x / widthPx).coerceIn(0f, 1f) * durationMs).roundToLong()

/**
 * What a touch at [x] takes hold of: the handle within [slopPx] of it (the nearer when both are), else the playhead. When the two handles
 * are so close that both are in reach, the side of the touch decides, so each can still be pulled apart.
 */
fun trimTouch(x: Float, startX: Float, endX: Float, slopPx: Float): TrimTarget {
    val nearStart = abs(x - startX) <= slopPx
    val nearEnd = abs(x - endX) <= slopPx
    return when {
        nearStart && nearEnd -> if (x < (startX + endX) / 2f) TrimTarget.Start else TrimTarget.End
        nearStart -> TrimTarget.Start
        nearEnd -> TrimTarget.End
        else -> TrimTarget.Position
    }
}

/** The result of a step: the trim, and where the picture shown should be. */
data class TrimStep(val edit: VideoEdit, val positionMs: Long)

/**
 * Moves [target] by [frames] pictures of [frameMs] each (negative to go back). A handle stays inside the video and apart from the other (see
 * [VideoEdit.trimmedTo]); the picture shown follows the handle that moved, or the playhead.
 */
fun nudged(target: TrimTarget, frames: Int, frameMs: Long, edit: VideoEdit, positionMs: Long, durationMs: Long): TrimStep {
    val delta = frames * frameMs
    val end = edit.endOf(durationMs)
    return when (target) {
        TrimTarget.Start -> edit.trimmedTo(edit.startMs + delta, end, durationMs).let { TrimStep(it, it.startMs) }
        TrimTarget.End -> edit.trimmedTo(edit.startMs, end + delta, durationMs).let { TrimStep(it, it.endOf(durationMs)) }
        TrimTarget.Position -> TrimStep(edit, (positionMs + delta).coerceIn(0L, durationMs))
    }
}
