package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GifSettingsTest {
    @Test
    fun `the frame count follows the length and the rate`() {
        assertEquals(100, gifFrameCount(10_000L, 10))
        assertEquals(120, gifFrameCount(15_000L, 8))
        assertEquals(1, gifFrameCount(10L, 10))
        assertEquals(1, gifFrameCount(0L, 15))
    }

    @Test
    fun `a part that is too long for the frame limit is refused`() {
        assertTrue(gifFits(30_000L, 10))
        assertFalse(gifFits(30_500L, 10))
        assertEquals(30_000L, gifMaxClipMillis(10))
        assertEquals(37_500L, gifMaxClipMillis(8))
        assertEquals(20_000L, gifMaxClipMillis(15))
        assertTrue(gifFits(gifMaxClipMillis(15), 15))
    }

    @Test
    fun `a frame never lasts less than two hundredths of a second`() {
        assertEquals(10, gifDelayCentiseconds(10))
        assertEquals(13, gifDelayCentiseconds(8))
        assertEquals(7, gifDelayCentiseconds(15))
        assertEquals(2, gifDelayCentiseconds(100))
    }

    @Test
    fun `the gif is the video's shape with a cut longer side`() {
        assertEquals(PixelSize(480, 270), gifOutputSize(PixelSize(1920, 1080), 480))
        assertEquals(PixelSize(270, 480), gifOutputSize(PixelSize(1080, 1920), 480))
        assertEquals(PixelSize(320, 180), gifOutputSize(PixelSize(320, 180), 640))
    }

    @Test
    fun `the gif name keeps the base`() {
        assertEquals("clip.gif", gifFileName("clip.mp4"))
        assertEquals("a.b.gif", gifFileName("a.b.mkv"))
        assertEquals("noext.gif", gifFileName("noext"))
    }
}
