package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingNamesTest {
    private val primary = "/storage/emulated/0"

    @Test fun `a document of the internal storage maps to its path`() {
        assertEquals("$primary/Download/a.cbz", documentIdToPath("primary:Download/a.cbz", primary))
    }

    @Test fun `a document of a card maps under its volume`() {
        assertEquals("/storage/1234-ABCD/Photos/a.jpg", documentIdToPath("1234-ABCD:Photos/a.jpg", primary))
    }

    @Test fun `a raw path is kept when it lies in a storage`() {
        assertEquals("/storage/emulated/0/Download/a.pdf", documentIdToPath("raw:/storage/emulated/0/Download/a.pdf", primary))
        assertNull(documentIdToPath("raw:/data/data/app/files/x", primary))
    }

    @Test fun `a step that climbs out or a bare root is refused`() {
        assertNull(documentIdToPath("primary:../../data/x", primary))
        assertNull(documentIdToPath("primary:a/../b", primary))
        assertNull(documentIdToPath("primary:", primary))
        assertNull(documentIdToPath("nocolon", primary))
        assertNull(documentIdToPath("raw:/storage/emulated/0/../../data/x", primary))
    }

    @Test fun `only shared storage paths are allowed`() {
        assertTrue(isInsideStorage("/storage/emulated/0/a"))
        assertTrue(isInsideStorage("/sdcard/a"))
        assertFalse(isInsideStorage("/data/user/0/app/files/a"))
        assertFalse(isInsideStorage("/storage/emulated/0/../../data/x"))
    }

    @Test fun `a name loses its folder, controls and leading dots`() {
        assertEquals("a.cbz", safeIncomingName("../../etc/a.cbz", null))
        assertEquals("a.cbz", safeIncomingName("C:\\dir\\a.cbz", null))
        assertEquals("hidden.txt", safeIncomingName("..hidden.txt", null))
        assertEquals("ab.txt", safeIncomingName("a\u0000b.txt", null))
    }

    @Test fun `an empty name becomes file and takes the extension of its type`() {
        assertEquals("file.pdf", safeIncomingName(null, "application/pdf"))
        assertEquals("scan.jpg", safeIncomingName("scan", "image/jpeg"))
        assertEquals("scan", safeIncomingName("scan", "application/octet-stream"))
    }

    @Test fun `a very long name is cut and keeps its extension`() {
        val name = safeIncomingName("x".repeat(300) + ".pdf", null)
        assertTrue(name.toByteArray().size <= 120)
        assertTrue(name.endsWith(".pdf"))
    }
}
