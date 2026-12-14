package com.sonson.zettaiexplorer.domain

/** Largest bitmap width we render a page at: keeps one page under ~16 MB even on very wide screens. */
const val MaxPdfRenderWidthPx = 2000

/** Widest bitmap of a zoomed page: beyond this, the zoom only magnifies it. */
const val MaxZoomedPdfRenderWidthPx = 3000

/** Most pixels one page bitmap may hold (4 bytes each). */
const val MaxRenderPixels = 12_000_000L

/** Width to render pages at: the available width, clamped, then multiplied by the settled [zoom] up to a limit. */
fun pdfRenderWidth(availableWidthPx: Int, zoom: Float = 1f): Int {
    val base = availableWidthPx.coerceIn(1, MaxPdfRenderWidthPx)
    return if (zoom <= 1f) base else (base * zoom).toInt().coerceAtMost(MaxZoomedPdfRenderWidthPx)
}

/** [widthPx], narrowed when a page of this [aspectRatio] (width / height) would need more than [MaxRenderPixels]. */
fun boundedRenderWidth(widthPx: Int, aspectRatio: Float): Int =
    minOf(widthPx, kotlin.math.sqrt(MaxRenderPixels * aspectRatio.toDouble()).toInt()).coerceAtLeast(1)

/** Height in pixels of a page of [pageWidth] x [pageHeight] points scaled to [targetWidthPx]; 0 for an empty page. */
fun scaledPageHeight(targetWidthPx: Int, pageWidth: Int, pageHeight: Int): Int {
    if (pageWidth <= 0 || pageHeight <= 0 || targetWidthPx <= 0) return 0
    return Math.round(targetWidthPx.toLong() * pageHeight / pageWidth.toDouble()).toInt()
}
