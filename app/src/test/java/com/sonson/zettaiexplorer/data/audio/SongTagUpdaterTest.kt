package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SongTagUpdaterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var editor: FakeTagEditor
    private lateinit var ops: FileOperations
    private lateinit var updater: SongTagUpdater
    private val rescanned = mutableListOf<String>()
    private val before = SongTags(title = "Old", artist = "Band", track = 2)

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        editor = FakeTagEditor().also { it.held["original"] = before }
        ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }))
        updater = SongTagUpdater(Dispatchers.Unconfined, editor, ops) { rescanned += it }
    }

    private fun song(name: String = "song.mp3") = File(root, "music/$name").apply { parentFile!!.mkdirs(); writeText("original") }

    private fun leftovers(dir: File) = dir.listFiles().orEmpty().map { it.name }.filter { ".part." in it }

    @Test
    fun theNewTagsAreInPlaceUnderTheSameName() = runTest {
        val file = song()
        val after = before.copy(title = "New", year = 1999)
        assertEquals(SongTagSave.Saved, updater.save(file.path, before, after))
        assertEquals(after, (updater.load(file.path) as SongTagRead.Read).tags)
        assertEquals(listOf("song.mp3"), file.parentFile!!.listFiles()!!.map { it.name })
    }

    @Test
    fun theOldFileGoesToTheTrashAndCanBeRestored() = runTest {
        val file = song()
        updater.save(file.path, before, before.copy(title = "New"))
        val trashed = ops.listTrash()
        assertEquals(1, trashed.size)
        assertEquals(file.path, trashed.single().originalPath)
        assertEquals("original", File(trashed.single().storedPath).readText())
    }

    @Test
    fun theMediaIndexIsToldTheFile() = runTest {
        val file = song()
        updater.save(file.path, before, before.copy(album = "Disc"))
        assertEquals(listOf(file.path), rescanned)
    }

    @Test
    fun aFailedWriteLeavesTheOriginalAndNoCopy() = runTest {
        val file = song()
        editor.failWrite = true
        assertEquals(SongTagSave.Failed(SongTagFailure.CouldNotWrite), updater.save(file.path, before, before.copy(title = "New")))
        assertEquals("original", file.readText())
        assertTrue(leftovers(file.parentFile!!).isEmpty())
        assertTrue(ops.listTrash().isEmpty())
        assertTrue(rescanned.isEmpty())
    }

    @Test
    fun aResultThatReadsBackWrongIsThrownAway() = runTest {
        val file = song()
        editor.corruptWrite = true
        assertEquals(SongTagSave.Failed(SongTagFailure.NotVerified), updater.save(file.path, before, before.copy(title = "New")))
        assertEquals("original", file.readText())
        assertTrue(leftovers(file.parentFile!!).isEmpty())
        assertTrue(ops.listTrash().isEmpty())
    }

    @Test
    fun aFileThatCannotBeTrashedIsNotReplaced() = runTest {
        val file = song()
        val noTrash = FileOperations(Dispatchers.Unconfined, VolumeTrash({ emptyList() }))
        val result = SongTagUpdater(Dispatchers.Unconfined, editor, noTrash) { rescanned += it }.save(file.path, before, before.copy(title = "New"))
        assertEquals(SongTagSave.Failed(SongTagFailure.CouldNotTrash), result)
        assertEquals("original", file.readText())
        assertTrue(leftovers(file.parentFile!!).isEmpty())
    }

    @Test
    fun aMissingFileIsReported() = runTest {
        val gone = File(root, "music/gone.mp3").path
        assertEquals(SongTagSave.Failed(SongTagFailure.Missing), updater.save(gone, before, before.copy(title = "New")))
        assertEquals(SongTagRead.Failed(SongTagFailure.Missing), updater.load(gone))
    }

    @Test
    fun nothingChangedMeansNothingWritten() = runTest {
        val file = song()
        assertEquals(SongTagSave.Saved, updater.save(file.path, before, before))
        assertEquals("original", file.readText())
        assertTrue(ops.listTrash().isEmpty())
        assertTrue(rescanned.isEmpty())
        assertFalse(File(file.parentFile, ".song.part.mp3").exists())
    }

    private val picture = byteArrayOf(1, 2, 3, 4)

    @Test
    fun aNewCoverAloneIsEnoughToSave() = runTest {
        val file = song()
        assertEquals(SongTagSave.Saved, updater.save(file.path, before, before, CoverEdit.Replace(picture)))
        val read = updater.load(file.path) as SongTagRead.Read
        assertTrue(picture.contentEquals(read.cover))
        assertEquals(1, ops.listTrash().size)
    }

    @Test
    fun aCoverThatDoesNotComeBackIsThrownAway() = runTest {
        val file = song()
        editor.dropCover = true
        assertEquals(SongTagSave.Failed(SongTagFailure.NotVerified), updater.save(file.path, before, before, CoverEdit.Replace(picture)))
        assertEquals("original", file.readText())
        assertTrue(ops.listTrash().isEmpty())
    }

    @Test
    fun aCoverCanBeRemovedAndTheOthersAreKeptOtherwise() = runTest {
        val file = song()
        editor.covers["original"] = picture
        updater.save(file.path, before, before.copy(title = "New"))
        assertTrue(picture.contentEquals((updater.load(file.path) as SongTagRead.Read).cover))
        updater.save(file.path, before.copy(title = "New"), before.copy(title = "New"), CoverEdit.Remove)
        assertEquals(null, (updater.load(file.path) as SongTagRead.Read).cover)
    }
}
