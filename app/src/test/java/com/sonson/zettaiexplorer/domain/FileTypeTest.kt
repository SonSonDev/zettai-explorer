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
        assertEquals(FileType.Html, fileTypeOf("Index.HTML", false))
        assertEquals(FileType.Html, fileTypeOf("old.htm", false))
        assertEquals(FileType.Markdown, fileTypeOf("README.MD", false))
        assertEquals(FileType.Markdown, fileTypeOf("notes.markdown", false))
        assertEquals(FileType.Text, fileTypeOf("server.LOG", false))
        assertEquals(FileType.Text, fileTypeOf("data.json", false))
        assertEquals(FileType.Other, fileTypeOf("noextension", false))
    }

    @Test
    fun soundFilesAreAudioAndVideoContainersStayVideo() {
        for (name in listOf("song.mp3", "voice.M4A", "a.aac", "b.wav", "c.flac", "d.ogg", "e.opus", "f.wma", "g.amr", "h.mid")) {
            assertEquals(name, FileType.Audio, fileTypeOf(name, false))
        }
        assertEquals(FileType.Video, fileTypeOf("clip.mp4", false))
        assertEquals(FileType.Video, fileTypeOf("clip.webm", false))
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
