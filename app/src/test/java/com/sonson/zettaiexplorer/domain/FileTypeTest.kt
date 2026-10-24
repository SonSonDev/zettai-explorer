package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FileTypeTest {
    @Test
    fun detectsTypesCaseInsensitively() {
        assertEquals(FileType.Image, fileTypeOf("IMG_0001.JPG", false))
        assertEquals(FileType.Gif, fileTypeOf("loop.gif", false))
        assertEquals(FileType.Video, fileTypeOf("clip.mp4", false))
        assertEquals(FileType.Pdf, fileTypeOf("doc.Pdf", false))
        assertEquals(FileType.Apk, fileTypeOf("app.apk", false))
    }

    @Test
    fun unknownOrMissingExtensionIsOther() {
        assertEquals(FileType.Other, fileTypeOf("README", false))
        assertEquals(FileType.Other, fileTypeOf("archive.xyz", false))
    }

    @Test
    fun directoryWinsOverExtension() {
        assertEquals(FileType.Folder, fileTypeOf("photos.jpg", true))
    }
}
