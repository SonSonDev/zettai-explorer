package com.sonson.zettaiexplorer.data.archive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ArchiveExecutorTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val tracker = ArchiveTracker()
    private val store by lazy { ArchiveJobStore(File(temp.root, "jobs")) }
    private val executor by lazy { ArchiveExecutor(store, tracker, dispatcher = Dispatchers.Unconfined) }

    private fun zip(name: String, vararg entries: Pair<String, String>): File {
        val file = File(temp.root, name)
        ZipOutputStream(file.outputStream()).use { out ->
            for ((entry, content) in entries) {
                out.putNextEntry(ZipEntry(entry))
                out.write(content.toByteArray())
                out.closeEntry()
            }
        }
        return file
    }

    @Test
    fun anExtractionJobRunsReportsAndCleansUp() = runBlocking {
        val archive = zip("a.zip", "x.txt" to "hello", "d/y.txt" to "yy")
        val job = ArchiveJob("j1", ArchiveKind.Extract, temp.root.path, "a", emptyList(), archive.path)
        store.save(job)
        val seen = mutableListOf<Int>()
        val result = executor.run(job) { seen += it.done }
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals("hello", File(result.output!!, "x.txt").readText())
        assertEquals(2, seen.max())
        assertFalse(tracker.busy)
        assertNull(store.load("j1"))
    }

    @Test
    fun aZipJobMakesTheArchive() = runBlocking {
        val file = temp.newFile("n.txt").also { it.writeText("note") }
        val job = ArchiveJob("j2", ArchiveKind.Zip, temp.root.path, "n.zip", listOf(file.path))
        val result = executor.run(job)
        assertEquals(ArchiveEnd.Completed, result.end)
        assertTrue(File(temp.root, "n.zip").isFile)
        assertFalse(tracker.busy)
    }

    @Test
    fun aFormatNobodyReadsEndsAsUnreadableNotStuckBusy() = runBlocking {
        val odd = temp.newFile("a.rar")
        val job = ArchiveJob("j3", ArchiveKind.Extract, temp.root.path, "a", emptyList(), odd.path)
        val result = executor.run(job)
        assertEquals(ArchiveEnd.Unreadable, result.end)
        assertFalse(tracker.busy)
    }

    @Test
    fun theJobStoreRoundTripsAndForgetsADamagedFile() {
        val job = ArchiveJob("j4", ArchiveKind.Zip, "/dest", "a (1).zip", listOf("/x/é.txt", "/x/tab\there"), null)
        store.save(job)
        assertEquals(job, store.load("j4"))
        File(temp.root, "jobs/j5.json").writeText("not json")
        assertNull(store.load("j5"))
    }
}
