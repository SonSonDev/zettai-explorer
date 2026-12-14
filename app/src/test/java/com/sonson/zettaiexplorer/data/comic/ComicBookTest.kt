package com.sonson.zettaiexplorer.data.comic

import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ComicBookTest {
    @get:Rule val folder = TemporaryFolder()

    private fun zip(vararg entries: Pair<String, String>): File {
        val file = folder.newFile("book.cbz")
        ZipOutputStream(file.outputStream()).use { out ->
            entries.forEach { (name, content) ->
                out.putNextEntry(ZipEntry(name))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    @Test
    fun `reads the pages in reading order`() {
        val book = ComicBook.open(zip("p10.jpg" to "ten", "p2.jpg" to "two", "info.xml" to "x"))
        assertEquals(2, book.pageCount)
        assertArrayEquals("two".toByteArray(), book.page(0))
        assertArrayEquals("ten".toByteArray(), book.page(1))
        book.close()
    }

    @Test
    fun `a closed book gives no page`() {
        val book = ComicBook.open(zip("1.jpg" to "one"))
        book.close()
        assertNull(book.page(0))
    }

    @Test
    fun `an oversized page is refused`() {
        val book = ComicBook.open(zip("1.jpg" to "0123456789"), maxPageBytes = 4)
        assertNull(book.page(0))
        book.close()
    }

    @Test
    fun `a file that is not a zip fails with an IOException`() {
        val file = folder.newFile("broken.cbz").apply { writeText("not a zip") }
        assertThrows(IOException::class.java) { ComicBook.open(file) }
    }

    @Test
    fun `reads the ComicInfo file, wherever it is`() {
        val file = java.io.File.createTempFile("info", ".cbz").apply { deleteOnExit() }
        java.util.zip.ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(java.util.zip.ZipEntry("book/comicinfo.xml"))
            out.write("<Tags>a</Tags>".toByteArray())
            out.closeEntry()
        }
        val book = ComicBook.open(file)
        try {
            org.junit.Assert.assertEquals("<Tags>a</Tags>", book.info())
        } finally {
            book.close()
        }
    }
}
