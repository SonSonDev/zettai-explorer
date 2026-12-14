package com.sonson.zettaiexplorer.domain

/** How far a column of pages can be zoomed, and where a double tap lands. */
const val MaxScrollZoom = 5f
const val DoubleTapScrollZoom = 2.5f

/** The scroll offset that keeps the content under [focus] (a view coordinate) in place when the content is rescaled. */
fun zoomedOffset(offset: Float, focus: Float, oldScale: Float, newScale: Float): Float =
    (offset + focus) * (newScale / oldScale) - focus

/** Keeps a horizontal pan inside content that is [scale] times as wide as the view. */
fun clampPan(offset: Float, viewport: Float, scale: Float): Float = offset.coerceIn(0f, (viewport * (scale - 1f)).coerceAtLeast(0f))
