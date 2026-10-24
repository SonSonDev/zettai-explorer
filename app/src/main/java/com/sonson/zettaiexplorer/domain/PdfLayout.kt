package com.sonson.zettaiexplorer.domain

/** Largest bitmap width we render a page at: keeps one page under ~16 MB even on very wide screens. */
const val MaxPdfRenderWidthPx = 2000

/** Width to render pages at: the available width, clamped to [MaxPdfRenderWidthPx] and at least 1. */
fun pdfRenderWidth(availableWidthPx: Int): Int = availableWidthPx.coerceIn(1, MaxPdfRenderWidthPx)

/** Height in pixels of a page of [pageWidth] x [pageHeight] points scaled to [targetWidthPx]; 0 for an empty page. */
fun scaledPageHeight(targetWidthPx: Int, pageWidth: Int, pageHeight: Int): Int {
    if (pageWidth <= 0 || pageHeight <= 0 || targetWidthPx <= 0) return 0
    return Math.round(targetWidthPx.toLong() * pageHeight / pageWidth.toDouble()).toInt()
}
