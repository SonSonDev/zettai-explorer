package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorAdjustTest {
    private fun colour(adjust: ColorAdjust, filter: PhotoFilter, r: Float, g: Float, b: Float): Triple<Float, Float, Float> =
        applyColorMatrix(requireNotNull(colorMatrixOf(adjust, filter)), r, g, b)

    @Test
    fun `nothing changed gives no matrix`() {
        assertNull(colorMatrixOf(ColorAdjust(), PhotoFilter.None))
    }

    @Test
    fun `brightness lifts every channel and stays inside the range`() {
        val (r, g, b) = colour(ColorAdjust(brightness = 50), PhotoFilter.None, 100f, 100f, 100f)
        assertEquals(175f, r, 0.01f)
        assertEquals(r, g, 0.01f)
        assertEquals(r, b, 0.01f)
        assertEquals(255f, colour(ColorAdjust(brightness = 100), PhotoFilter.None, 200f, 200f, 200f).first, 0.01f)
        assertEquals(0f, colour(ColorAdjust(brightness = -100), PhotoFilter.None, 100f, 100f, 100f).first, 0.01f)
    }

    @Test
    fun `contrast leaves the middle grey and pushes the rest away from it`() {
        val adjust = ColorAdjust(contrast = 50)
        assertEquals(127.5f, colour(adjust, PhotoFilter.None, 127.5f, 127.5f, 127.5f).first, 0.01f)
        assertTrue(colour(adjust, PhotoFilter.None, 200f, 200f, 200f).first > 200f)
        assertTrue(colour(adjust, PhotoFilter.None, 50f, 50f, 50f).first < 50f)
    }

    @Test
    fun `no saturation makes every colour grey and a grey stays itself`() {
        val (r, g, b) = colour(ColorAdjust(saturation = -100), PhotoFilter.None, 200f, 50f, 30f)
        assertEquals(r, g, 0.01f)
        assertEquals(g, b, 0.01f)
        assertEquals(90f, colour(ColorAdjust(saturation = -100), PhotoFilter.None, 90f, 90f, 90f).first, 0.01f)
    }

    @Test
    fun `more saturation moves a colour away from its grey`() {
        val before = 200f - 50f
        val (r, _, b) = colour(ColorAdjust(saturation = 50), PhotoFilter.None, 200f, 100f, 50f)
        assertTrue(r - b > before)
    }

    @Test
    fun `mono is grey and sepia is warmer than its grey`() {
        val (mr, mg, mb) = colour(ColorAdjust(), PhotoFilter.Mono, 30f, 120f, 200f)
        assertEquals(mr, mg, 0.01f)
        assertEquals(mg, mb, 0.01f)
        val (sr, _, sb) = colour(ColorAdjust(), PhotoFilter.Sepia, 120f, 120f, 120f)
        assertTrue(sr > sb)
    }

    @Test
    fun `warm and cool lean opposite ways`() {
        val warm = colour(ColorAdjust(), PhotoFilter.Warm, 100f, 100f, 100f)
        val cool = colour(ColorAdjust(), PhotoFilter.Cool, 100f, 100f, 100f)
        assertTrue(warm.first > warm.third)
        assertTrue(cool.third > cool.first)
    }

    @Test
    fun `the filter is applied before the sliders`() {
        // Mono first, then the lift (20 on the slider is 30 on the 0 to 255 scale): still grey, and the grey plus 30.
        val (r, g, b) = colour(ColorAdjust(brightness = 20), PhotoFilter.Mono, 200f, 50f, 30f)
        assertEquals(r, g, 0.01f)
        assertEquals(g, b, 0.01f)
        val grey = colour(ColorAdjust(), PhotoFilter.Mono, 200f, 50f, 30f).first
        assertEquals(grey + 30f, r, 0.01f)
    }

    @Test
    fun `every filter gives a matrix and the alpha row is untouched`() {
        for (filter in PhotoFilter.entries.filter { it != PhotoFilter.None }) {
            val matrix = colorMatrixOf(ColorAdjust(), filter)
            assertNotNull(filter.name, matrix)
            assertEquals(listOf(0f, 0f, 0f, 1f, 0f), matrix!!.toList().subList(15, 20))
        }
    }

    @Test
    fun `an edit with only a colour change is not untouched`() {
        assertTrue(ImageEdit().isUntouched)
        assertEquals(false, ImageEdit(adjust = ColorAdjust(contrast = 5)).isUntouched)
        assertEquals(false, ImageEdit(filter = PhotoFilter.Sepia).isUntouched)
    }
}
