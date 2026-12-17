package com.sonson.zettaiexplorer.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScreenForFileTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(name: String) = tmp.newFile(name).path

    @Test fun `each type goes to its viewer`() {
        assertTrue(screenForFile(file("a.jpg"), 1) is Screen.Media)
        assertTrue(screenForFile(file("b.mp4"), 1) is Screen.Media)
        assertTrue(screenForFile(file("c.pdf"), 1) is Screen.PdfViewer)
        assertTrue(screenForFile(file("d.cbz"), 1) is Screen.Comic)
        assertTrue(screenForFile(file("e.md"), 1) is Screen.HtmlViewer)
        assertTrue(screenForFile(file("f.txt"), 1) is Screen.TextViewer)
        assertTrue(screenForFile(file("g.7z"), 1) is Screen.Archive)
    }

    @Test fun `a picture opens alone, not through its folder`() {
        assertEquals(true, (screenForFile(file("a.png"), 7) as Screen.Media).solo)
    }

    @Test fun `a missing file or a type with no viewer opens nothing`() {
        assertNull(screenForFile(File(tmp.root, "gone.pdf").path, 1))
        assertNull(screenForFile(file("h.apk"), 1))
        assertNull(screenForFile(file("i.mp3"), 1))
    }

    @Test fun `shared links never travel through a notification intent`() {
        val link = AppLink.Receive(listOf("content://example/1"))
        assertNull(link.argument)
        assertNull(AppLink.from(link.target, link.argument))
    }

    @Test fun `the tile link to the FTP page survives its trip through an intent`() {
        assertEquals(AppLink.Ftp, AppLink.from(AppLink.Ftp.target, AppLink.Ftp.argument))
    }

    @Test fun `a view link survives its trip through an intent`() {
        val link = AppLink.View("/storage/emulated/0/a.pdf")
        assertEquals(link, AppLink.from(link.target, link.argument))
    }
}
