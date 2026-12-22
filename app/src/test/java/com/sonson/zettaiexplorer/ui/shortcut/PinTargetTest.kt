package com.sonson.zettaiexplorer.ui.shortcut

import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.AppLink
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinTargetTest {
    @Test
    fun `a page opens in its viewer under its name without the extension`() {
        val target = pinTargetOf("/storage/emulated/0/Docs/notes.html", FileType.Html, inVault = false)
        assertEquals(PinTarget(AppLink.View("/storage/emulated/0/Docs/notes.html"), PinKind.Page, "notes"), target)
        assertEquals(PinKind.Page, pinTargetOf("/s/readme.md", FileType.Markdown, inVault = false)?.kind)
    }

    @Test
    fun `a comic and a folder have their own badge and link`() {
        assertEquals(PinTarget(AppLink.View("/s/Vol 1.cbz"), PinKind.Comic, "Vol 1"), pinTargetOf("/s/Vol 1.cbz", FileType.Comic, inVault = false))
        assertEquals(PinTarget(AppLink.OpenFolder("/s/Projects"), PinKind.Folder, "Projects"), pinTargetOf("/s/Projects", FileType.Folder, inVault = false))
    }

    @Test
    fun `other types are not offered`() {
        for (type in listOf(FileType.Image, FileType.Video, FileType.Audio, FileType.Pdf, FileType.Apk, FileType.Other)) {
            assertNull(pinTargetOf("/s/a.bin", type, inVault = false))
        }
    }

    @Test
    fun `nothing from the vault is ever offered`() {
        assertNull(pinTargetOf("/data/vault/a.html", FileType.Html, inVault = true))
        assertNull(pinTargetOf("/data/vault/Vol.cbz", FileType.Comic, inVault = true))
    }

    @Test
    fun `the same item always gets the same id and two items never share one`() {
        val page = pinTargetOf("/s/a.html", FileType.Html, false)!!
        assertEquals(page.id, pinTargetOf("/s/a.html", FileType.Html, false)!!.id)
        assertNotEquals(page.id, pinTargetOf("/s/b.html", FileType.Html, false)!!.id)
        assertNotEquals(page.id, pinTargetOf("/s/a", FileType.Folder, false)!!.id)
    }

    @Test
    fun `only a page or a comic outside the vault becomes the last opened shortcut`() {
        assertEquals(PinKind.Comic, lastOpenedTarget("/s/Vol 1.cbz", inVault = false)?.kind)
        assertEquals(PinKind.Page, lastOpenedTarget("/s/a.html", inVault = false)?.kind)
        assertNull(lastOpenedTarget("/s/photo.jpg", inVault = false))
        assertNull(lastOpenedTarget("/s/doc.pdf", inVault = false))
        assertNull(lastOpenedTarget("/data/vault/Vol.cbz", inVault = true))
    }

    @Test
    fun `the nearest folder that is left is the one a deleted item was in`() {
        val root = Files.createTempDirectory("pin").toFile()
        try {
            val deep = File(root, "a/b").apply { mkdirs() }
            assertEquals(deep, nearestExistingFolder(File(deep, "gone.html").path))
            assertEquals(root, nearestExistingFolder(File(root, "x/y/gone.cbz").path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `no folder is offered when even the volume is gone`() {
        assertNull(nearestExistingFolder("/zz-no-such-volume/Docs/gone.html"))
    }
}
