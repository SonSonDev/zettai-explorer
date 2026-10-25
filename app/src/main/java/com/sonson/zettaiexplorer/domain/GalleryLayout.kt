package com.sonson.zettaiexplorer.domain

import kotlin.math.min

/** How the Gallery lays its pictures out: square cells, rows of equal height, columns of equal width, or one picture at a time. */
enum class GalleryLayout { Grid, Mosaic, Masonry, Column }

/** How big the pictures are drawn: more of them on the screen, or fewer and larger. */
enum class GalleryDensity {
    Dense,
    Normal,
    Roomy,
    ;

    /** The smallest width of a cell in the grid and the masonry, from the theme's [base]. */
    fun cellMinDp(base: Float): Float = base * when (this) {
        Dense -> 0.75f
        Normal -> 1f
        Roomy -> 1.5f
    }

    /** The height rows of the mosaic aim at. */
    val rowHeightDp: Float
        get() = when (this) {
            Dense -> 90f
            Normal -> 120f
            Roomy -> 180f
        }
}

private const val MinAspect = 0.4f
private const val MaxAspect = 3f

/**
 * Width over height of a picture as it is shown, from the size the media index stores and the turn (in degrees, clockwise) it
 * should be displayed with: a quarter turn swaps the sides. A missing size gives a square; extreme panoramas and slivers are
 * held between 0.4 and 3 so a single one cannot make a row or a column absurd.
 */
fun displayAspect(width: Int, height: Int, orientation: Int): Float {
    if (width <= 0 || height <= 0) return 1f
    val turned = orientation % 180 != 0
    val ratio = if (turned) height.toFloat() / width else width.toFloat() / height
    return ratio.coerceIn(MinAspect, MaxAspect)
}

/**
 * Which day an item of the timeline belongs to, when the days take [sizes] items one after the other (each its header, then its
 * pictures or rows): the date scroller names the day under the thumb with it. An index past the end is the last day; no day gives 0.
 */
fun groupIndexAt(index: Int, sizes: List<Int>): Int {
    var start = 0
    for ((group, size) in sizes.withIndex()) {
        start += size
        if (index < start) return group
    }
    return (sizes.size - 1).coerceAtLeast(0)
}

/** One row of the mosaic: the [count] pictures starting at [start] share this [heightDp]. */
data class MosaicRow(val start: Int, val count: Int, val heightDp: Float)

/** A row may be this much under the target (in height, or in the width of its narrowest picture) before it is closed: a tolerance, so 3 squares of 118 dp still count as a row of 120. */
private const val MinFit = 0.9f

/** The last row is stretched to the width of the screen unless that would make it more than this many times the target high. */
private const val MaxRowHeightFactor = 2.4f

/**
 * Cuts pictures with these [aspects] into rows as wide as [widthDp] (cells [spacingDp] apart), every picture of a row at the same height and
 * as wide as its shape says, so each row is exactly as wide as the screen. The idea is Aves's (looking ahead): before a picture joins a row, we
 * ask what the row would be with it, and when the row would get lower than the target, or its narrowest picture would get narrower than the
 * target, the row is closed first. So rows stay close to [targetHeightDp] or higher, and a tall thin picture is never squeezed into a sliver
 * between others. A row that would then be too tall (few pictures, all tall) keeps growing instead. The last row is stretched like the others,
 * unless it would be taller than [MaxRowHeightFactor] times the target: it then stops at that height and leaves room at its right.
 */
fun mosaicRows(aspects: List<Float>, widthDp: Float, targetHeightDp: Float, spacingDp: Float): List<MosaicRow> {
    if (aspects.isEmpty() || widthDp <= 0f || targetHeightDp <= 0f) return emptyList()
    val smallest = targetHeightDp * MinFit
    val tallest = targetHeightDp * MaxRowHeightFactor
    fun room(count: Int) = widthDp - spacingDp * (count - 1)
    val rows = ArrayList<MosaicRow>()
    var start = 0
    var sum = 0f
    var narrowest = Float.MAX_VALUE
    for (index in aspects.indices) {
        val aspect = aspects[index]
        val count = index - start
        if (count > 0) {
            val nextRoom = room(count + 1)
            val nextSum = sum + aspect
            val nextNarrowestWidth = nextRoom * min(aspect, narrowest) / nextSum
            val nextHeight = nextRoom / nextSum
            if (nextNarrowestWidth < smallest || nextHeight < smallest) {
                val height = room(count) / sum
                if (height <= tallest) {
                    rows += MosaicRow(start, count, height)
                    start = index
                    sum = 0f
                    narrowest = Float.MAX_VALUE
                }
            }
        }
        sum += aspect
        narrowest = min(narrowest, aspect)
    }
    val count = aspects.size - start
    rows += MosaicRow(start, count, min(room(count) / sum, tallest))
    return rows
}
