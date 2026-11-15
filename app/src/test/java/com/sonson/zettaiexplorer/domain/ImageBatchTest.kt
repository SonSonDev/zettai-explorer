package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageBatchTest {
    @Test
    fun noRequestIsANoop() {
        assertTrue(ImageBatchOptions().isNoop)
        assertFalse(ImageBatchOptions(size = BatchSize.Percent50).isNoop)
        assertFalse(ImageBatchOptions(format = BatchFormat.Webp).isNoop)
        assertFalse(ImageBatchOptions(withoutLocation = true).isNoop)
    }

    @Test
    fun theSizeBecomesTheEditorsResize() {
        assertEquals(ResizeSpec.Original, ImageBatchOptions().edit().resize)
        assertEquals(ResizeSpec.Percent(25), ImageBatchOptions(size = BatchSize.Percent25).edit().resize)
        assertEquals(ResizeSpec.LongSide(1280), ImageBatchOptions(size = BatchSize.Side1280).edit().resize)
    }

    @Test
    fun keepWritesWhatTheEditorWouldAndTheOtherFormatsAreForced() {
        val keep = ImageBatchOptions()
        assertEquals(SaveFormat.Png, keep.formatFor("a.png"))
        assertEquals(SaveFormat.Webp, keep.formatFor("a.WEBP"))
        assertEquals(SaveFormat.Jpeg, keep.formatFor("a.heic"))
        assertEquals(SaveFormat.Jpeg, ImageBatchOptions(format = BatchFormat.Jpeg).formatFor("a.png"))
        assertEquals(SaveFormat.Webp, ImageBatchOptions(format = BatchFormat.Webp).formatFor("a.jpg"))
    }

    @Test
    fun theNameTellsWhatChanged() {
        assertEquals("photo-1280px.jpg", ImageBatchOptions(size = BatchSize.Side1280).resultName("photo.jpg"))
        assertEquals("photo-50pct-nogps.jpg", ImageBatchOptions(size = BatchSize.Percent50, withoutLocation = true).resultName("photo.jpg"))
        assertEquals("photo-nogps.jpeg", ImageBatchOptions(withoutLocation = true).resultName("photo.jpeg"))
    }

    @Test
    fun aChangeOfFormatAloneIsToldByTheExtension() {
        assertEquals("photo.jpg", ImageBatchOptions().resultName("photo.heic"))
        assertEquals("shot.webp", ImageBatchOptions(format = BatchFormat.Webp).resultName("shot.png"))
        assertEquals("shot-25pct.webp", ImageBatchOptions(size = BatchSize.Percent25, format = BatchFormat.Webp).resultName("shot.png"))
    }

    @Test
    fun theLocationIsOnlyDroppedWhereAFileCouldCarryOne() {
        val options = ImageBatchOptions(withoutLocation = true)
        assertTrue(options.dropsLocation("a.jpg"))
        assertFalse(options.dropsLocation("a.png"))
        assertFalse(ImageBatchOptions().dropsLocation("a.jpg"))
        // A PNG copy has no place to remove, so its name does not claim it.
        assertEquals("a-50pct.png", options.copy(size = BatchSize.Percent50).resultName("a.png"))
    }

    @Test
    fun onlyStillPicturesAreProcessed() {
        assertTrue(isBatchImage("a.jpg"))
        assertTrue(isBatchImage("a.PNG"))
        assertFalse(isBatchImage("a.gif"))
        assertFalse(isBatchImage("a.mp4"))
        assertFalse(isBatchImage("a.txt"))
    }
}
