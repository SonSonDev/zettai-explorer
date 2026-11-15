package com.sonson.zettaiexplorer.data.images

import android.graphics.Bitmap
import com.sonson.zettaiexplorer.data.archive.ArchiveEnd
import com.sonson.zettaiexplorer.data.archive.ArchiveFailure
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.domain.BatchFormat
import com.sonson.zettaiexplorer.domain.BatchSize
import com.sonson.zettaiexplorer.domain.HiddenZone
import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import com.sonson.zettaiexplorer.domain.ImageEdit
import com.sonson.zettaiexplorer.domain.ResizeSpec
import com.sonson.zettaiexplorer.domain.SaveFormat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ImageBatchProcessorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** Writes the target for real and remembers how it was asked to; [fail] names the files it refuses. */
    private class FakeEditor(val fail: Map<String, SaveFailure> = emptyMap()) : ImageEditing {
        class Call(val source: File, val edit: ImageEdit, val format: SaveFormat, val target: File, val keepDate: Boolean, val withLocation: Boolean)

        val calls = mutableListOf<Call>()

        override suspend fun open(file: File, maxSide: Int): OpenedImage? = null

        override fun turned(source: Bitmap, edit: ImageEdit): Bitmap = source

        override fun hidden(source: Bitmap, zones: List<HiddenZone>): Bitmap = source

        override suspend fun save(source: File, edit: ImageEdit, format: SaveFormat, target: File, keepDate: Boolean, withLocation: Boolean): SaveOutcome {
            calls += Call(source, edit, format, target, keepDate, withLocation)
            fail[source.name]?.let { return SaveOutcome.Failed(it) }
            target.writeText("copy of ${source.name}")
            return SaveOutcome.Saved
        }
    }

    private fun picture(path: String): File = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("original") }

    @Test
    fun eachPictureGetsACopyNextToItAndTheOriginalIsUntouched() = runTest {
        val a = picture("one/a.jpg")
        val b = picture("two/b.png")
        val editor = FakeEditor()
        val result = ImageBatchProcessor(editor).process(listOf(a.path, b.path), ImageBatchOptions(size = BatchSize.Side1280))
        assertEquals(ArchiveKind.Images, result.kind)
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(2, result.done)
        assertEquals(2, result.total)
        assertTrue(File(tmp.root, "one/a-1280px.jpg").isFile)
        assertTrue(File(tmp.root, "two/b-1280px.png").isFile)
        assertEquals("original", a.readText())
        assertEquals("original", b.readText())
        assertEquals(File(tmp.root, "one/a-1280px.jpg").path, result.output)
    }

    @Test
    fun theOptionsReachTheEditor() = runTest {
        val a = picture("a.heic")
        val editor = FakeEditor()
        ImageBatchProcessor(editor).process(listOf(a.path), ImageBatchOptions(size = BatchSize.Percent50, format = BatchFormat.Webp, withoutLocation = true))
        val call = editor.calls.single()
        assertEquals(ResizeSpec.Percent(50), call.edit.resize)
        assertEquals(SaveFormat.Webp, call.format)
        assertTrue("the date is kept so the copy lies beside the original", call.keepDate)
        // A WebP never carries a place, so nothing is asked to be dropped.
        assertTrue(call.withLocation)
    }

    @Test
    fun theLocationIsDroppedFromAJpegCopy() = runTest {
        val a = picture("a.jpg")
        val editor = FakeEditor()
        ImageBatchProcessor(editor).process(listOf(a.path), ImageBatchOptions(withoutLocation = true))
        assertFalse(editor.calls.single().withLocation)
    }

    @Test
    fun aCopyNeverOverwritesAFile() = runTest {
        val a = picture("a.jpg")
        File(tmp.root, "a-50pct.jpg").writeText("someone else's")
        val result = ImageBatchProcessor(FakeEditor()).process(listOf(a.path), ImageBatchOptions(size = BatchSize.Percent50))
        assertEquals("someone else's", File(tmp.root, "a-50pct.jpg").readText())
        assertTrue(File(tmp.root, "a-50pct (1).jpg").isFile)
        assertEquals(1, result.done)
    }

    @Test
    fun aFailureIsNamedAndTheOthersGoOn() = runTest {
        val good = picture("good.jpg")
        val bad = picture("bad.jpg")
        val full = picture("full.jpg")
        val editor = FakeEditor(mapOf("bad.jpg" to SaveFailure.Unreadable, "full.jpg" to SaveFailure.CouldNotWrite))
        val result = ImageBatchProcessor(editor).process(listOf(bad.path, good.path, full.path), ImageBatchOptions(size = BatchSize.Percent25))
        assertEquals(ArchiveEnd.Completed, result.end)
        assertEquals(1, result.done)
        assertEquals(mapOf(bad.path to ArchiveFailure.Unreadable, full.path to ArchiveFailure.WriteFailed), result.failures.associate { it.path to it.reason })
    }

    @Test
    fun whenNothingWasCopiedTheJobFailed() = runTest {
        val bad = picture("bad.jpg")
        val result = ImageBatchProcessor(FakeEditor(mapOf("bad.jpg" to SaveFailure.TooBig))).process(listOf(bad.path), ImageBatchOptions(size = BatchSize.Percent25))
        assertEquals(ArchiveEnd.Failed, result.end)
        assertNull(result.output)
    }

    @Test
    fun aMissingSourceIsReportedNotCrashed() = runTest {
        val result = ImageBatchProcessor(FakeEditor()).process(listOf(File(tmp.root, "gone.jpg").path), ImageBatchOptions(size = BatchSize.Percent25))
        assertEquals(ArchiveEnd.Failed, result.end)
        assertEquals(listOf(ArchiveFailure.Unreadable), result.failures.map { it.reason })
    }

    @Test
    fun aStopKeepsWhatWasAlreadyWritten() = runTest {
        val a = picture("a.jpg")
        val b = picture("b.jpg")
        var asked = 0
        val result = ImageBatchProcessor(FakeEditor()).process(listOf(a.path, b.path), ImageBatchOptions(size = BatchSize.Percent25), isCancelled = { asked++ >= 1 })
        assertEquals(ArchiveEnd.Cancelled, result.end)
        assertEquals(1, result.done)
        assertEquals(2, result.total)
        assertTrue(File(tmp.root, "a-25pct.jpg").isFile)
        assertFalse(File(tmp.root, "b-25pct.jpg").exists())
    }

    @Test
    fun progressCountsThePicturesDone() = runTest {
        val a = picture("a.jpg")
        val b = picture("b.jpg")
        val seen = mutableListOf<Triple<Int, Int, String>>()
        ImageBatchProcessor(FakeEditor()).process(listOf(a.path, b.path), ImageBatchOptions(size = BatchSize.Percent25), onProgress = { seen += Triple(it.done, it.total, it.current) })
        assertEquals(listOf(Triple(0, 2, "a.jpg"), Triple(1, 2, "b.jpg"), Triple(2, 2, "")), seen)
    }
}
