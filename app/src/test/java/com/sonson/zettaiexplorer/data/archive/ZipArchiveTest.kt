package com.sonson.zettaiexplorer.data.archive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipArchiveTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val extractor = ArchiveExtractor(ZipFormat)

    private fun zipOf(name: String, vararg entries: Pair<String, String?>): File {
        val file = File(temp.root, name)
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((entryName, content) in entries) {
                zip.putNextEntry(ZipEntry(entryName).apply { time = 1_700_000_000_000L })
                if (content != null) zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return file
    }

    private fun tree(root: File): Set<String> =
        root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).path.replace('\\', '/') }.toSet()

    @Test
    fun listsTheEntriesOfAZip() {
        val zip = zipOf("a.zip", "x.txt" to "hello", "dir/" to null, "dir/y.txt" to "yy")
        val entries = ZipFormat.list(zip)
        assertEquals(listOf("x.txt", "dir", "dir/y.txt"), entries.map { it.path })
        assertEquals(listOf(false, true, false), entries.map { it.isDirectory })
        assertEquals(5L, entries[0].sizeBytes)
    }

    @Test
    fun extractsEverythingIntoANewFolderKeepingTheDates() {
        val zip = zipOf("a.zip", "x.txt" to "hello", "dir/y.txt" to "yy")
        val result = extractor.extract(zip, emptySet(), temp.root, "a")
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(2, result.done)
        val out = File(result.output!!)
        assertEquals("a", out.name)
        assertEquals(setOf("x.txt", "dir/y.txt"), tree(out))
        assertEquals("hello", File(out, "x.txt").readText())
        assertTrue(kotlin.math.abs(File(out, "x.txt").lastModified() - 1_700_000_000_000L) < 4000)
        assertFalse(File(temp.root, ".a.part").exists())
    }

    @Test
    fun neverOverwritesAnExistingFolder() {
        val zip = zipOf("a.zip", "x.txt" to "new")
        File(temp.root, "a").mkdir()
        File(temp.root, "a/x.txt").writeText("old")
        val result = extractor.extract(zip, emptySet(), temp.root, "a")
        assertEquals("a (1)", File(result.output!!).name)
        assertEquals("old", File(temp.root, "a/x.txt").readText())
    }

    @Test
    fun extractsOnlyTheSelectionEachItemAtTheTop() {
        val zip = zipOf("a.zip", "docs/a.md" to "A", "docs/deep/b.md" to "B", "readme.txt" to "R", "other/c.txt" to "C")
        val result = extractor.extract(zip, setOf("docs/deep", "readme.txt"), temp.root, "picked")
        assertEquals(setOf("deep/b.md", "readme.txt"), tree(File(result.output!!)))
        assertEquals(2, result.done)
    }

    @Test
    fun refusesAnEntryThatWouldLeaveTheFolderAndExtractsTheOthers() {
        val zip = zipOf("evil.zip", "../evil.txt" to "bad", "good.txt" to "ok")
        val result = extractor.extract(zip, emptySet(), temp.root, "evil")
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(listOf(ArchiveFailure.Unsafe), result.failures.map { it.reason })
        assertEquals(setOf("good.txt"), tree(File(result.output!!)))
        assertFalse(File(temp.root, "evil.txt").exists())
        assertFalse(File(temp.root.parentFile, "evil.txt").exists())
    }

    @Test
    fun aStopLeavesNoFolderBehind() {
        val zip = zipOf("a.zip", "1.txt" to "1", "2.txt" to "2", "3.txt" to "3")
        var checks = 0
        val result = extractor.extract(zip, emptySet(), temp.root, "a", isCancelled = { ++checks > 3 })
        assertEquals(ArchiveEnd.Cancelled, result.end)
        assertNull(result.output)
        assertFalse(File(temp.root, "a").exists())
        assertFalse(File(temp.root, ".a.part").exists())
    }

    @Test
    fun anUnreadableArchiveIsReportedNotThrown() {
        val notZip = File(temp.root, "x.zip").also { it.writeText("this is not a zip") }
        assertEquals(ArchiveEnd.Unreadable, extractor.extract(notZip, emptySet(), temp.root, "x").end)
        assertFalse(File(temp.root, "x").exists())
    }

    @Test
    fun aDamagedEntryIsReportedAndTheOthersExtracted() {
        val zip = zipOf("a.zip", "ok.txt" to "fine fine fine fine", "bad.txt" to "damaged damaged damaged damaged")
        // Flip a byte inside the stored data of the second entry.
        val bytes = zip.readBytes()
        val marker = "bad.txt".toByteArray()
        val at = (0..bytes.size - marker.size).first { i -> marker.indices.all { bytes[i + it] == marker[it] } }
        bytes[at + marker.size + 4] = (bytes[at + marker.size + 4].toInt() xor 0x55).toByte()
        zip.writeBytes(bytes)
        val result = extractor.extract(zip, emptySet(), temp.root, "a")
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(listOf(ArchiveFailure.Damaged), result.failures.map { it.reason })
        assertEquals(setOf("ok.txt"), tree(File(result.output!!)))
    }

    @Test
    fun refusesWhenThereIsNotEnoughRoom() {
        val zip = zipOf("a.zip", "x.txt" to "hello")
        val tight = ArchiveExtractor(ZipFormat, freeSpace = { 2 })
        assertEquals(ArchiveEnd.NoSpace, tight.extract(zip, emptySet(), temp.root, "a").end)
        assertFalse(File(temp.root, "a").exists())
    }

    @Test
    fun zipsFilesAndFoldersThenReadsThemBack() {
        val src = temp.newFolder("src")
        File(src, "a.txt").writeText("alpha")
        File(src, "sub").mkdir()
        File(src, "sub/b.txt").writeText("beta")
        File(src, "empty").mkdir()
        val single = File(temp.root, "note.txt").also { it.writeText("note") }
        val result = ZipWriter().create(listOf(src, single), temp.root, "bundle.zip")
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(3, result.done)
        val zip = File(result.output!!)
        assertEquals("bundle.zip", zip.name)
        val paths = ZipFormat.list(zip).map { it.path }.toSet()
        assertEquals(setOf("src", "src/a.txt", "src/sub", "src/sub/b.txt", "src/empty", "note.txt"), paths)
        val back = extractor.extract(zip, emptySet(), temp.root, "bundle")
        assertEquals("beta", File(back.output!!, "src/sub/b.txt").readText())
        assertEquals("note", File(back.output!!, "note.txt").readText())
        assertTrue(File(back.output!!, "src/empty").isDirectory)
        assertFalse(File(temp.root, ".bundle.zip.part").exists())
    }

    @Test
    fun theZipNeverReplacesAnExistingFile() {
        val file = temp.newFile("a.txt").also { it.writeText("a") }
        File(temp.root, "a.zip").writeText("precious")
        val result = ZipWriter().create(listOf(file), temp.root, "a.zip")
        assertEquals("a (1).zip", File(result.output!!).name)
        assertEquals("precious", File(temp.root, "a.zip").readText())
    }

    @Test
    fun aStoppedZipLeavesNothing() {
        val a = temp.newFile("a.txt").also { it.writeText("a") }
        val b = temp.newFile("b.txt").also { it.writeText("b") }
        var checks = 0
        val result = ZipWriter().create(listOf(a, b), temp.root, "x.zip", isCancelled = { ++checks > 2 })
        assertEquals(ArchiveEnd.Cancelled, result.end)
        assertNull(result.output)
        assertFalse(File(temp.root, "x.zip").exists())
        assertFalse(File(temp.root, ".x.zip.part").exists())
        assertNotNull(a)
    }
}
