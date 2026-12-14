package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollZoomTest {
    @Test
    fun `the content under the focus point stays under it`() {
        // Content point 100 + 50 = 150 becomes 300 at twice the scale, so it is still 50 px into the view.
        assertEquals(250f, zoomedOffset(offset = 100f, focus = 50f, oldScale = 1f, newScale = 2f), 0.01f)
        assertEquals(100f, zoomedOffset(offset = 250f, focus = 50f, oldScale = 2f, newScale = 1f), 0.01f)
    }

    @Test
    fun `the horizontal pan never leaves the content`() {
        assertEquals(0f, clampPan(offset = -20f, viewport = 1000f, scale = 2f), 0.01f)
        assertEquals(1000f, clampPan(offset = 1500f, viewport = 1000f, scale = 2f), 0.01f)
        assertEquals(0f, clampPan(offset = 300f, viewport = 1000f, scale = 1f), 0.01f)
    }

    @Test
    fun `a zoomed page is rendered finer, up to a limit`() {
        assertEquals(1000, pdfRenderWidth(1000))
        assertEquals(2500, pdfRenderWidth(1000, zoom = 2.5f))
        assertEquals(MaxZoomedPdfRenderWidthPx, pdfRenderWidth(1000, zoom = 5f))
    }

    @Test
    fun `a very tall page is rendered narrower to bound its memory`() {
        assertEquals(1000, boundedRenderWidth(1000, aspectRatio = 0.7f))
        // 3000 px wide at 1:10 would be 90 million pixels.
        val width = boundedRenderWidth(3000, aspectRatio = 0.1f)
        assertEquals(true, width.toLong() * (width * 10) <= MaxRenderPixels)
    }
}
