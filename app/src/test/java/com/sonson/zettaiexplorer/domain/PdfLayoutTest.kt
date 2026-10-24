package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfLayoutTest {
    @Test
    fun renderWidthIsClamped() {
        assertEquals(1080, pdfRenderWidth(1080))
        assertEquals(MaxPdfRenderWidthPx, pdfRenderWidth(5000))
        assertEquals(1, pdfRenderWidth(0))
    }

    @Test
    fun a4PageKeepsItsRatio() {
        // A4 = 595 x 842 points: 1080 * 842 / 595 = 1528.3
        assertEquals(1528, scaledPageHeight(1080, 595, 842))
        assertEquals(842, scaledPageHeight(595, 595, 842))
    }

    @Test
    fun landscapePageIsShorterThanWide() {
        // 1080 * 595 / 842 = 763.2
        assertEquals(763, scaledPageHeight(1080, 842, 595))
    }

    @Test
    fun emptyOrInvalidSizesGiveZero() {
        assertEquals(0, scaledPageHeight(1080, 0, 842))
        assertEquals(0, scaledPageHeight(1080, 595, 0))
        assertEquals(0, scaledPageHeight(0, 595, 842))
    }
}
