package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportNameTest {
    @Test
    fun `the tags go before the extension`() {
        assertEquals("clip-cut-2x.mp4", taggedFileName("clip.mp4", listOf("cut", "2x")))
        assertEquals("photo-crop.jpg", taggedFileName("photo.jpg", listOf("crop")))
        assertEquals("a.b-muted.mp4", taggedFileName("a.b.mp4", listOf("muted")))
        assertEquals("noext-crop", taggedFileName("noext", listOf("crop")))
    }

    @Test
    fun `no tag still changes the name and only four are kept`() {
        assertEquals("clip-edit.mp4", taggedFileName("clip.mp4", emptyList()))
        assertEquals("clip-edit.mp4", taggedFileName("clip.mp4", listOf(" ", "")))
        assertEquals("clip-a-b-c-d.mp4", taggedFileName("clip.mp4", listOf("a", "b", "c", "d", "e")))
    }

    @Test
    fun `a very long name is cut short and stays under the limit`() {
        val name = taggedFileName("x".repeat(300) + ".mp4", listOf("cut", "2x"))

        assertTrue(name.endsWith("-cut-2x.mp4"))
        assertTrue(name.toByteArray(Charsets.UTF_8).size <= 240)
        val accents = taggedFileName("é".repeat(200) + ".mp4", listOf("cut"))
        assertTrue(accents.toByteArray(Charsets.UTF_8).size <= 240)
        assertTrue(accents.endsWith("-cut.mp4"))
    }

    @Test
    fun `speeds are written without a useless decimal`() {
        assertEquals("2x", speedTag(2f))
        assertEquals("0.5x", speedTag(0.5f))
        assertEquals("1.5x", speedTag(1.5f))
        assertEquals("0.75x", speedTag(0.75f))
        assertEquals("4x", speedTag(4f))
    }

    @Test
    fun `a video says what it changed in a fixed order`() {
        assertEquals(listOf("cut", "2x"), videoNameTags(cut = true, cropped = false, speed = 2f, muted = false, height = null))
        assertEquals(listOf("muted"), videoNameTags(false, false, 1f, true, null))
        assertEquals(listOf("crop", "540p"), videoNameTags(false, true, 1f, false, 540))
        assertEquals(listOf("cut", "muted", "360p"), videoNameTags(true, false, 1f, true, 360))
        assertEquals(emptyList<String>(), videoNameTags(false, false, 1f, false, null))
    }

    @Test
    fun `a captured picture says where in the video it was taken`() {
        assertEquals("clip-frame-0m12s.jpg", frameFileName("clip.mp4", 12_400L))
        assertEquals("clip-frame-1m05s.jpg", frameFileName("clip.mp4", 65_000L))
        assertEquals("clip-frame-1h02m03s.jpg", frameFileName("clip.mp4", 3_723_000L))
        assertEquals("clip-frame-0m00s.jpg", frameFileName("clip.mp4", -5L))
        assertEquals("noext-frame-0m01s.jpg", frameFileName("noext", 1_999L))
    }

    @Test
    fun `a gif says its rate and size`() {
        assertEquals(listOf("10fps", "480"), gifNameTags(cut = false, fps = 10, side = 480))
        assertEquals(listOf("cut", "15fps", "320"), gifNameTags(cut = true, fps = 15, side = 320))
        assertEquals("clip-10fps-480.gif", taggedFileName("clip.gif", gifNameTags(false, 10, 480)))
    }

    @Test
    fun `a picture says what it changed in a fixed order`() {
        val edit = ImageEdit(
            quarterTurns = 1, mirrored = true, crop = CropRect(0f, 0f, 0.5f, 0.5f), resize = ResizeSpec.LongSide(1280),
            adjust = ColorAdjust(brightness = 10), filter = PhotoFilter.Sepia,
            zones = listOf(HiddenZone(CropRect(0f, 0f, 0.1f, 0.1f), HideStyle.Blur)),
        )

        assertEquals(listOf("crop", "rotate", "flip", "1280px", "light", "sepia", "hide", "nogps"), imageNameTags(edit, withoutLocation = true))
        assertEquals(listOf("crop", "rotate", "flip", "1280px"), imageNameTags(edit, true).take(MaxNameTags))
        assertEquals(listOf("50pct"), imageNameTags(ImageEdit(resize = ResizeSpec.Percent(50)), false))
        assertEquals(listOf("nogps"), imageNameTags(ImageEdit(), withoutLocation = true))
        assertEquals(emptyList<String>(), imageNameTags(ImageEdit(), false))
    }
}
