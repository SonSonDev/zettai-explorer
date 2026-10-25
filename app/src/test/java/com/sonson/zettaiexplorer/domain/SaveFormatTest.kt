package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SaveFormatTest {
    @Test
    fun pngAndWebpStayAndTheRestBecomesJpeg() {
        assertEquals(SaveFormat.Png, saveFormatFor("a.PNG"))
        assertEquals(SaveFormat.Webp, saveFormatFor("a.webp"))
        assertEquals(SaveFormat.Jpeg, saveFormatFor("a.jpg"))
        assertEquals(SaveFormat.Jpeg, saveFormatFor("a.jpeg"))
        assertEquals(SaveFormat.Jpeg, saveFormatFor("a.heic"))
        assertEquals(SaveFormat.Jpeg, saveFormatFor("a.avif"))
        assertEquals(SaveFormat.Jpeg, saveFormatFor("noextension"))
    }

    @Test
    fun aCopyKeepsTheNameWhenTheFormatStaysAndTheExtensionWhenItIsJpegWrittenOtherwise() {
        assertEquals("photo.jpg", editedFileName("photo.jpg", SaveFormat.Jpeg))
        assertEquals("photo.jpeg", editedFileName("photo.jpeg", SaveFormat.Jpeg))
        assertEquals("shot.PNG", editedFileName("shot.PNG", SaveFormat.Png))
    }

    @Test
    fun aChangedFormatChangesTheExtension() {
        assertEquals("photo.jpg", editedFileName("photo.heic", SaveFormat.Jpeg))
        assertEquals("photo.jpg", editedFileName("photo.bmp", SaveFormat.Jpeg))
        assertEquals("photo.jpg", editedFileName("photo", SaveFormat.Jpeg))
        assertEquals("my.holiday.jpg", editedFileName("my.holiday.avif", SaveFormat.Jpeg))
    }
}
