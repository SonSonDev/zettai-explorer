package com.sonson.zettaiexplorer.domain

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

/**
 * Cuts pictures with these [aspects] into rows as wide as [widthDp] (cells [spacingDp] apart): a row takes pictures until it
 * would be at least [targetHeightDp] high, then every picture of it is scaled so the row is exactly as wide as the screen. The
 * last row keeps the target height instead of being stretched.
 */
fun mosaicRows(aspects: List<Float>, widthDp: Float, targetHeightDp: Float, spacingDp: Float): List<MosaicRow> {
    if (aspects.isEmpty() || widthDp <= 0f || targetHeightDp <= 0f) return emptyList()
    val rows = ArrayList<MosaicRow>()
    var start = 0
    var sum = 0f
    for (index in aspects.indices) {
        sum += aspects[index]
        val count = index - start + 1
        val room = widthDp - spacingDp * (count - 1)
        // At the target height these pictures would fill the row or more: close it, scaled to fit.
        if (sum * targetHeightDp >= room) {
            rows += MosaicRow(start, count, room / sum)
            start = index + 1
            sum = 0f
        }
    }
    if (start < aspects.size) rows += MosaicRow(start, aspects.size - start, targetHeightDp)
    return rows
}
