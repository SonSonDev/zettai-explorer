package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditTest {
    private val duration = 60_000L

    @Test
    fun `a new edit keeps the whole video and is untouched`() {
        val edit = VideoEdit()
        assertEquals(duration, edit.clipLength(duration))
        assertEquals(duration, edit.endOf(duration))
        assertTrue(edit.isUntouched(duration))
    }

    @Test
    fun `any change makes the edit touched`() {
        assertFalse(VideoEdit(startMs = 1_000L).isUntouched(duration))
        assertFalse(VideoEdit(endMs = 30_000L).isUntouched(duration))
        assertFalse(VideoEdit(muted = true).isUntouched(duration))
        assertFalse(VideoEdit(resize = ResizeSpec.Percent(50)).isUntouched(duration))
    }

    @Test
    fun `trimming keeps the handles inside the video and apart`() {
        val trimmed = VideoEdit().trimmedTo(10_000L, 25_000L, duration)
        assertEquals(10_000L, trimmed.startMs)
        assertEquals(25_000L, trimmed.endMs)
        assertEquals(15_000L, trimmed.clipLength(duration))

        val crossed = VideoEdit().trimmedTo(40_000L, 20_000L, duration)
        assertEquals(40_000L, crossed.startMs)
        assertEquals(40_000L + MinClipMillis, crossed.endMs)

        val outside = VideoEdit().trimmedTo(-5_000L, 90_000L, duration)
        assertEquals(0L, outside.startMs)
        assertNull(outside.endMs)

        val atTheEnd = VideoEdit().trimmedTo(59_900L, 60_000L, duration)
        assertEquals(duration - MinClipMillis, atTheEnd.startMs)
        assertNull(atTheEnd.endMs)
    }

    @Test
    fun `an end at the very end counts as no end`() {
        assertNull(VideoEdit().trimmedTo(5_000L, duration, duration).endMs)
        assertTrue(VideoEdit().trimmedTo(0L, duration, duration).isUntouched(duration))
    }

    @Test
    fun `a speed alone is a change and it shortens or stretches the result`() {
        assertFalse(VideoEdit(speed = 2f).isUntouched(duration))
        assertTrue(VideoEdit(speed = 1f).isUntouched(duration))
        assertEquals(30_000L, VideoEdit(speed = 2f).outputLength(duration))
        assertEquals(120_000L, VideoEdit(speed = 0.5f).outputLength(duration))
        assertEquals(15_000L, VideoEdit().trimmedTo(0L, 30_000L, duration).copy(speed = 2f).outputLength(duration))
        assertEquals(duration, VideoEdit().outputLength(duration))
    }

    @Test
    fun `the output size never grows and is always even`() {
        assertEquals(PixelSize(1920, 1080), videoOutputSize(PixelSize(1920, 1080), ResizeSpec.Original))
        assertEquals(PixelSize(960, 540), videoOutputSize(PixelSize(1920, 1080), ResizeSpec.Percent(50)))
        assertEquals(PixelSize(1280, 720), videoOutputSize(PixelSize(1920, 1080), ResizeSpec.LongSide(1280)))
        assertEquals(PixelSize(1920, 1080), videoOutputSize(PixelSize(1920, 1080), ResizeSpec.LongSide(4000)))
        val odd = videoOutputSize(PixelSize(1001, 563), ResizeSpec.Percent(75))
        assertEquals(0, odd.width % 2)
        assertEquals(0, odd.height % 2)
        assertEquals(PixelSize(1000, 562), videoOutputSize(PixelSize(1001, 563), ResizeSpec.Original))
    }

    @Test
    fun `the exported name is an mp4 with the same base`() {
        assertEquals("clip.mp4", videoEditedFileName("clip.mov"))
        assertEquals("clip.mp4", videoEditedFileName("clip.mp4"))
        assertEquals("a.b.mp4", videoEditedFileName("a.b.mkv"))
        assertEquals("noext.mp4", videoEditedFileName("noext"))
    }
}
