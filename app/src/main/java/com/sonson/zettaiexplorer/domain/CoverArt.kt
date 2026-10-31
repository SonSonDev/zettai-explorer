package com.sonson.zettaiexplorer.domain

import kotlin.math.max
import kotlin.math.roundToInt

/** What the edit form does with the picture embedded in the song: nothing, put [Replace] in, or take it out. */
sealed interface CoverEdit {
    data object Keep : CoverEdit

    /** [jpeg] is already reduced (see [coverSize]) and encoded: it is what ends up in the file. */
    class Replace(val jpeg: ByteArray) : CoverEdit {
        override fun equals(other: Any?) = other is Replace && jpeg.contentEquals(other.jpeg)
        override fun hashCode() = jpeg.contentHashCode()
    }

    data object Remove : CoverEdit
}

/** The longest side of an embedded cover: what players expect, and it keeps each song light (a few hundred KB). */
const val CoverMaxSide = 1_000

/** The size a picture of [width] x [height] is reduced to for a cover: its longest side at most [CoverMaxSide], same shape, never enlarged. */
fun coverSize(width: Int, height: Int): PixelSize {
    val longest = max(width, height)
    if (longest <= CoverMaxSide) return PixelSize(max(width, 1), max(height, 1))
    val scale = CoverMaxSide.toFloat() / longest
    return PixelSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
}
