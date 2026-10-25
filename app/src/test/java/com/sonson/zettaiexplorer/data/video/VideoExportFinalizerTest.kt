package com.sonson.zettaiexplorer.data.video

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VideoExportFinalizerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class FakeIndex : MediaIndex {
        val rescanned = mutableListOf<String>()
        override suspend fun all(): List<IndexedMedia> = emptyList()
        override suspend fun rescan(paths: List<String>) {
            rescanned += paths
        }
    }

    private val index = FakeIndex()
    private var forgotten = 0

    private fun finalizer() = VideoExportFinalizer(
        FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) })),
        index,
        forgetPictures = { forgotten++ },
    )

    private fun file(name: String, text: String): File = File(tmp.root, name).apply { writeText(text) }

    /** A job that only removes the sound: its copy is called "<name>-muted.mp4". */
    private fun job(source: File, replace: Boolean) = VideoExportJob(source.path, 0L, null, true, null, replace)

    @Test
    fun `a copy is named after what it changed, keeps the original untouched and takes its date`() = runBlocking {
        val source = file("clip.mp4", "old").also { it.setLastModified(1_700_000_000_000L) }
        val part = file(".clip-muted.mp4.part", "new")

        val outcome = finalizer().finish(job(source, replace = false), part)

        assertEquals(FinalizeOutcome.Saved("clip-muted.mp4", replaced = false), outcome)
        assertEquals("old", source.readText())
        assertEquals("new", File(tmp.root, "clip-muted.mp4").readText())
        assertEquals(1_700_000_000_000L, File(tmp.root, "clip-muted.mp4").lastModified())
        assertFalse(part.exists())
        assertEquals(listOf(File(tmp.root, "clip-muted.mp4").path), index.rescanned)
    }

    @Test
    fun `the same export twice gets a free name the second time`() = runBlocking {
        val source = file("clip.mp4", "old")
        file("clip-muted.mp4", "first")
        val part = file(".x.part", "second")

        val outcome = finalizer().finish(job(source, replace = false), part)

        assertEquals(FinalizeOutcome.Saved("clip-muted (1).mp4", replaced = false), outcome)
        assertEquals("first", File(tmp.root, "clip-muted.mp4").readText())
    }

    @Test
    fun `a copy of another format is an mp4 with its own name`() = runBlocking {
        val source = file("clip.mov", "old")
        val part = file(".x.part", "new")

        val outcome = finalizer().finish(job(source, replace = false), part)

        assertEquals(FinalizeOutcome.Saved("clip-muted.mp4", replaced = false), outcome)
        assertTrue(File(tmp.root, "clip-muted.mp4").exists())
        assertTrue(source.exists())
    }

    @Test
    fun `a replacement sends the original to the trash and takes its place`() = runBlocking {
        val source = file("clip.mp4", "old")
        val part = file(".clip.mp4.edit", "new")

        val outcome = finalizer().finish(job(source, replace = true), part)

        assertEquals(FinalizeOutcome.Saved("clip.mp4", replaced = true), outcome)
        assertEquals("new", source.readText())
        assertTrue(File(tmp.root, ".trash").walkTopDown().any { it.isFile && it.name == "clip.mp4" && it.readText() == "old" })
        assertEquals(1, forgotten)
        assertEquals(listOf(source.path, source.path), index.rescanned)
    }

    @Test
    fun `replacing a mov leaves an mp4 and the mov in the trash`() = runBlocking {
        val source = file("clip.mov", "old")
        val part = file(".clip.mp4.edit", "new")

        val outcome = finalizer().finish(job(source, replace = true), part)

        assertEquals(FinalizeOutcome.Saved("clip.mp4", replaced = true), outcome)
        assertFalse(source.exists())
        assertEquals("new", File(tmp.root, "clip.mp4").readText())
    }

    @Test
    fun `a missing original fails and leaves no partial file`() = runBlocking {
        val source = File(tmp.root, "gone.mp4")
        val part = file(".gone.part", "new")

        val outcome = finalizer().finish(job(source, replace = true), part)

        assertEquals(FinalizeOutcome.Failed, outcome)
        assertFalse(part.exists())
    }

    @Test
    fun `a gif is saved as a gif next to the video and the video stays`() = runBlocking {
        val source = file("clip.mp4", "video").also { it.setLastModified(1_700_000_000_000L) }
        val part = file(".x.part", "gif")

        val outcome = finalizer().finish(VideoExportJob(source.path, 0L, null, true, null, replace = false, gifFps = 10, gifSide = 480), part)

        assertEquals(FinalizeOutcome.Saved("clip-10fps-480.gif", replaced = false), outcome)
        assertEquals("video", source.readText())
        assertEquals("gif", File(tmp.root, "clip-10fps-480.gif").readText())
    }
}
