package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RedactTest {
    private fun grey(v: Int) = (0xFF shl 24) or (v shl 16) or (v shl 8) or v

    @Test
    fun `pixelate gives each block its average and keeps blocks apart`() {
        // 4 x 2, blocks of 2: left block {0, 100, 0, 100} averages 50, right block is 200 everywhere.
        val pixels = intArrayOf(grey(0), grey(100), grey(200), grey(200), grey(0), grey(100), grey(200), grey(200))
        pixelate(pixels, 4, 2, 2)
        assertEquals(List(2) { grey(50) } + List(2) { grey(200) } + List(2) { grey(50) } + List(2) { grey(200) }, pixels.toList())
    }

    @Test
    fun `pixelate handles a block bigger than the picture and a ragged edge`() {
        val pixels = IntArray(6) { grey(it * 10) } // 3 x 2
        pixelate(pixels, 3, 2, 10)
        assertTrue(pixels.all { it == pixels[0] })
        val ragged = IntArray(5) { grey(if (it < 4) 0 else 255) } // 5 x 1, blocks of 4 then 1
        pixelate(ragged, 5, 1, 4)
        assertEquals(grey(0), ragged[0])
        assertEquals(grey(255), ragged[4])
    }

    @Test
    fun `blur leaves a flat picture alone`() {
        val pixels = IntArray(30) { grey(120) }
        boxBlur(pixels, 6, 5, 2)
        assertTrue(pixels.all { it == grey(120) })
    }

    @Test
    fun `blur spreads a bright point and lowers its peak`() {
        val width = 9
        val pixels = IntArray(width * width) { grey(0) }
        pixels[4 * width + 4] = grey(255)
        boxBlur(pixels, width, width, 1)
        val centre = pixels[4 * width + 4] and 0xFF
        val neighbour = pixels[4 * width + 5] and 0xFF
        assertTrue(centre in 1..254)
        assertTrue(neighbour > 0)
        assertTrue(pixels[0] and 0xFF == 0)
    }

    @Test
    fun `blur with no radius changes nothing`() {
        val pixels = intArrayOf(grey(0), grey(255), grey(0))
        boxBlur(pixels, 3, 1, 0)
        assertEquals(listOf(grey(0), grey(255), grey(0)), pixels.toList())
    }

    @Test
    fun `a zone in pixels stays inside the picture and is at least one pixel`() {
        assertEquals(PixelRect(10, 20, 30, 40), pixelRectOf(CropRect(0.1f, 0.2f, 0.4f, 0.6f), 100, 100))
        val thin = pixelRectOf(CropRect(0.5f, 0.5f, 0.5f, 0.5f), 100, 100)
        assertTrue(thin.width >= 1 && thin.height >= 1)
        val edge = pixelRectOf(CropRect(0.95f, 0.95f, 1f, 1f), 100, 100)
        assertEquals(100, edge.x + edge.width)
        assertEquals(100, edge.y + edge.height)
    }

    @Test
    fun `strength follows the zone and never falls under four`() {
        assertEquals(4, hideStrength(10, 10))
        assertEquals(50, hideStrength(300, 400))
    }

    private fun assertSameZone(expected: CropRect, actual: ImageEdit) {
        val r = actual.zones.single().rect
        assertEquals(expected.left, r.left, 0.0001f)
        assertEquals(expected.top, r.top, 0.0001f)
        assertEquals(expected.right, r.right, 0.0001f)
        assertEquals(expected.bottom, r.bottom, 0.0001f)
    }

    @Test
    fun `zones turn and flip with the picture`() {
        val rect = CropRect(0.1f, 0.2f, 0.3f, 0.5f)
        val edit = ImageEdit(zones = listOf(HiddenZone(rect, HideStyle.Blur)))
        assertSameZone(rect, edit.rotatedRight().rotatedRight().rotatedRight().rotatedRight())
        assertSameZone(rect, edit.rotatedRight().rotatedLeft())
        assertSameZone(rect, edit.flippedHorizontally().flippedHorizontally())
        assertSameZone(rect, edit.flippedVertically().flippedVertically())
        assertSameZone(CropRect(0.5f, 0.1f, 0.8f, 0.3f), edit.rotatedRight())
        assertEquals(HideStyle.Blur, edit.rotatedRight().zones.single().style)
        assertEquals(false, edit.isUntouched)
    }
}
