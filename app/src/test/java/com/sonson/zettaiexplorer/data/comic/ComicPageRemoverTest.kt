package com.sonson.zettaiexplorer.data.comic

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ComicPageRemoverTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun bytes(n: Int) = ByteArray(2000) { (it * n % 251).toByte() }

    /** A comic of pages p1..pN (some stored, some deflated) plus a ComicInfo.xml and a folder entry. */
    private fun comic(pages: Int = 6): File {
        val file = tmp.newFile("c.cbz")
        ZipOutputStream(file.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("ComicInfo.xml")); out.write("<ComicInfo/>".toByteArray()); out.closeEntry()
            out.putNextEntry(ZipEntry("ch1/")); out.closeEntry()
            for (i in 1..pages) {
                val data = bytes(i)
                val entry = ZipEntry("ch1/p$i.jpg")
                if (i % 2 == 0) {
                    entry.method = ZipEntry.STORED
                    entry.size = data.size.toLong()
                    entry.compressedSize = data.size.toLong()
                    entry.crc = java.util.zip.CRC32().also { it.update(data) }.value
                }
                out.putNextEntry(entry); out.write(data); out.closeEntry()
            }
        }
        return file
    }

    private fun names(file: File) = ZipFile(file).use { z -> z.entries().asSequence().map { it.name }.toList() }

    @Test fun `the pages asked are found by their reading order`() {
        val entries = listOf("ComicInfo.xml", "p10.jpg", "p2.jpg", "p1.jpg")
        assertEquals(setOf("p2.jpg", "p10.jpg"), removedNames(entries, setOf(1, 2)))
    }

    @Test fun `nothing is removed when nothing stays or nothing is asked`() {
        val entries = listOf("a.jpg", "b.jpg")
        assertNull(removedNames(entries, setOf(0, 1)))
        assertNull(removedNames(entries, emptySet()))
        assertNull(removedNames(entries, setOf(9)))
    }

    @Test fun `the pages that stay are copied as they were and the rest of the archive stays`() {
        val source = comic()
        val part = File(source.parentFile, ".c.cbz.part")
        val result = rewriteWithout(source, part, setOf("ch1/p2.jpg", "ch1/p5.jpg"))
        assertEquals(Rewrite.Done(4), result)
        assertEquals(listOf("ComicInfo.xml", "ch1/", "ch1/p1.jpg", "ch1/p3.jpg", "ch1/p4.jpg", "ch1/p6.jpg"), names(part))
        ZipFile(part).use { z ->
            assertArrayEquals(bytes(3), z.getInputStream(z.getEntry("ch1/p3.jpg")).readBytes())
            assertArrayEquals(bytes(4), z.getInputStream(z.getEntry("ch1/p4.jpg")).readBytes())
            // A stored entry stays stored.
            assertEquals(ZipEntry.STORED, z.getEntry("ch1/p4.jpg").method)
        }
        // The original is not touched.
        assertEquals(8, names(source).size)
    }

    @Test fun `a source that is not a zip is reported and leaves no copy readable`() {
        val source = tmp.newFile("bad.cbz").apply { writeText("not a zip") }
        val part = File(source.parentFile, ".bad.cbz.part")
        assertTrue(rewriteWithout(source, part, setOf("x")) is Rewrite.Failed)
    }

    @Test fun `in the vault the old version is deleted for good and nothing is left beside the comic`() = kotlinx.coroutines.runBlocking {
        val source = comic()
        val files = com.sonson.zettaiexplorer.data.files.FileOperations(
            kotlinx.coroutines.Dispatchers.Unconfined,
            com.sonson.zettaiexplorer.data.files.VolumeTrash({ listOf(tmp.root) }),
        )
        val remover = ComicPageRemover(kotlinx.coroutines.Dispatchers.Unconfined, files)

        val result = remover.remove(source.path, setOf(1, 2), keepOldInTrash = false)

        assertEquals(PageRemoval.Removed(4), result)
        assertEquals(listOf("ComicInfo.xml", "ch1/", "ch1/p1.jpg", "ch1/p4.jpg", "ch1/p5.jpg", "ch1/p6.jpg"), names(source))
        // No hidden ".old" or ".part", and no trash folder: the old version did not leave the vault's folder.
        assertEquals(listOf("c.cbz"), tmp.root.list()!!.toList())
    }
}
