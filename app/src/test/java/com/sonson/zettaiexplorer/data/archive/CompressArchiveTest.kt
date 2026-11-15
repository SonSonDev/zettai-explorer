package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.fileTypeOf
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.OutputStream

class CompressArchiveTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun tree(root: File): Set<String> =
        root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).path.replace('\\', '/') }.toSet()

    private fun extract(archive: File, selected: Set<String> = emptySet()) =
        ArchiveExtractor(archiveFormatOf(archive)!!).extract(archive, selected, temp.root, "out")

    private fun sevenZOf(name: String, vararg entries: Pair<String, String?>): File {
        val file = File(temp.root, name)
        SevenZOutputFile(file).use { out ->
            for ((entryName, content) in entries) {
                val entry = out.createArchiveEntry(File(temp.root, "unused"), entryName)
                entry.isDirectory = content == null
                out.putArchiveEntry(entry)
                if (content != null) out.write(content.toByteArray())
                out.closeArchiveEntry()
            }
        }
        return file
    }

    private fun tarTo(output: OutputStream, vararg entries: Pair<String, String?>, extra: (TarArchiveOutputStream) -> Unit = {}) {
        TarArchiveOutputStream(output).use { tar ->
            tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            for ((entryName, content) in entries) {
                val entry = TarArchiveEntry(if (content == null) "$entryName/" else entryName)
                entry.modTime = java.util.Date(1_700_000_000_000L)
                if (content != null) entry.size = content.toByteArray().size.toLong()
                tar.putArchiveEntry(entry)
                if (content != null) tar.write(content.toByteArray())
                tar.closeArchiveEntry()
            }
            extra(tar)
        }
    }

    private fun tarOf(name: String, vararg entries: Pair<String, String?>, wrap: (OutputStream) -> OutputStream = { it }, extra: (TarArchiveOutputStream) -> Unit = {}): File {
        val file = File(temp.root, name)
        tarTo(wrap(file.outputStream()), *entries, extra = extra)
        return file
    }

    @Test
    fun readsA7zAndExtractsIt() {
        val archive = sevenZOf("a.7z", "x.txt" to "hello", "dir" to null, "dir/y.txt" to "yy")
        assertEquals(setOf("x.txt", "dir", "dir/y.txt"), SevenZipFormat.list(archive).map { it.path }.toSet())
        val result = extract(archive)
        assertEquals(ArchiveEnd.Completed, result.end)
        val out = File(result.output!!)
        assertEquals(setOf("x.txt", "dir/y.txt"), tree(out))
        assertEquals("yy", File(out, "dir/y.txt").readText())
    }

    @Test
    fun extractsOnePickedItemOfA7z() {
        val archive = sevenZOf("a.7z", "x.txt" to "hello", "dir/y.txt" to "yy")
        val result = extract(archive, setOf("dir/y.txt"))
        assertEquals(setOf("y.txt"), tree(File(result.output!!)))
    }

    @Test
    fun readsAPlainTarAndKeepsDates() {
        val archive = tarOf("a.tar", "x.txt" to "hello", "dir" to null, "dir/y.txt" to "yy")
        val result = extract(archive)
        assertEquals(ArchiveEnd.Completed, result.end)
        val out = File(result.output!!)
        assertEquals(setOf("x.txt", "dir/y.txt"), tree(out))
        assertEquals(1_700_000_000_000L, File(out, "x.txt").lastModified())
    }

    @Test
    fun readsTarCompressedAsAWhole() {
        val gz = tarOf("a.tar.gz", "x.txt" to "g", wrap = { GzipCompressorOutputStream(it) })
        val tgz = tarOf("b.tgz", "x.txt" to "g", wrap = { GzipCompressorOutputStream(it) })
        val bz = tarOf("c.tar.bz2", "x.txt" to "b", wrap = { BZip2CompressorOutputStream(it) })
        val xz = tarOf("d.tar.xz", "x.txt" to "x", wrap = { XZCompressorOutputStream(it) })
        for ((archive, text) in listOf(gz to "g", tgz to "g", bz to "b", xz to "x")) {
            val entries = archiveFormatOf(archive)!!.list(archive)
            assertEquals(archive.name, listOf("x.txt"), entries.map { it.path })
            val result = extract(archive)
            assertEquals(archive.name, ArchiveEnd.Completed, result.end)
            assertEquals(text, File(result.output!!, "x.txt").readText())
        }
    }

    @Test
    fun aSingleCompressedFileIsAnArchiveOfOneEntry() {
        val gz = File(temp.root, "notes.txt.gz").also { f -> GzipCompressorOutputStream(f.outputStream()).use { it.write("one".toByteArray()) } }
        val bz = File(temp.root, "notes.txt.bz2").also { f -> BZip2CompressorOutputStream(f.outputStream()).use { it.write("two".toByteArray()) } }
        val xz = File(temp.root, "notes.txt.xz").also { f -> XZCompressorOutputStream(f.outputStream()).use { it.write("three".toByteArray()) } }
        for ((archive, text) in listOf(gz to "one", bz to "two", xz to "three")) {
            assertEquals(listOf("notes.txt"), archiveFormatOf(archive)!!.list(archive).map { it.path })
            val result = extract(archive)
            assertEquals(archive.name, ArchiveEnd.Completed, result.end)
            assertEquals(text, File(result.output!!, "notes.txt").readText())
        }
    }

    @Test
    fun aTarEntryThatClimbsOutIsRefusedAndTheRestIsExtracted() {
        val archive = tarOf("evil.tar", "ok.txt" to "fine", "../evil.txt" to "bad")
        val result = extract(archive)
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(setOf("ok.txt"), tree(File(result.output!!)))
        assertFalse(File(temp.root, "evil.txt").exists())
        assertEquals(listOf(ArchiveFailure.Unsafe), result.failures.map { it.reason })
    }

    @Test
    fun aTarSymbolicLinkIsRefused() {
        val archive = tarOf("link.tar", "ok.txt" to "fine") { tar ->
            val link = TarArchiveEntry("link", TarArchiveEntry.LF_SYMLINK)
            link.linkName = "/etc/passwd"
            tar.putArchiveEntry(link)
            tar.closeArchiveEntry()
        }
        val result = extract(archive)
        assertEquals(setOf("ok.txt"), tree(File(result.output!!)))
        assertEquals(listOf(ArchiveFailure.Unsafe), result.failures.map { it.reason })
    }

    @Test
    fun aTruncatedGzipIsReportedNotWrittenAsGarbage() {
        val full = File(temp.root, "big.txt.gz").also { f -> GzipCompressorOutputStream(f.outputStream()).use { it.write(ByteArray(200_000) { i -> (i * 31).toByte() }) } }
        val cut = File(temp.root, "cut.txt.gz").also { it.writeBytes(full.readBytes().copyOf((full.length() / 2).toInt())) }
        val result = extract(cut)
        assertTrue(result.end == ArchiveEnd.Failed || result.end == ArchiveEnd.Unreadable)
        assertFalse(File(temp.root, "out").exists())
        assertFalse(File(temp.root, ".out.part").exists())
    }

    @Test
    fun anUnreadableFileIsUnreadable() {
        val junk = File(temp.root, "junk.7z").also { it.writeText("this is not a 7z") }
        assertEquals(ArchiveEnd.Unreadable, extract(junk).end)
    }

    @Test
    fun theFormatIsChosenByTheName() {
        assertEquals(ZipFormat, archiveFormatOf(File("a.ZIP")))
        assertEquals(SevenZipFormat, archiveFormatOf(File("a.7z")))
        assertTrue(archiveFormatOf(File("a.tar.gz")) is TarFormat)
        assertTrue(archiveFormatOf(File("a.TGZ")) is TarFormat)
        assertTrue(archiveFormatOf(File("a.gz")) is SingleFileFormat)
        assertTrue(archiveFormatOf(File("a.txt.xz")) is SingleFileFormat)
        assertNull(archiveFormatOf(File("a.rar")))
        assertNull(archiveFormatOf(File("a.txt")))
    }

    @Test
    fun everyArchiveExtensionIsTheArchiveFileType() {
        for (ext in listOf("zip", "7z", "tar", "tgz", "tbz2", "txz", "gz", "bz2", "xz")) {
            assertEquals(ext, FileType.Archive, fileTypeOf("a.$ext", false))
            assertNotNull(archiveFormatOf(File("a.$ext")))
        }
        assertEquals(FileType.Other, fileTypeOf("a.rar", false))
    }
}
