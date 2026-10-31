package com.sonson.zettaiexplorer.ui.audio

import com.sonson.zettaiexplorer.data.audio.FakeTagEditor
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.data.audio.SongTagUpdater
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTagField
import com.sonson.zettaiexplorer.domain.SongTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class SongTagEditViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val editor = FakeTagEditor()
    private val stored = SongTags(title = "Old", artist = "Band", track = 2, year = 1999)
    private lateinit var song: File

    /** The pictures the "system picker" can hand over, by address; an unknown address is an unreadable image. */
    private val pictures = mapOf("content://pic/ok" to byteArrayOf(5, 6, 7))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val root = tmp.newFolder("storage")
        editor.held["original"] = stored
        song = File(root, "music/song.mp3").apply { parentFile!!.mkdirs(); writeText("original") }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(path: String = song.path): SongTagEditViewModel {
        val ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(song.parentFile!!.parentFile!!) }))
        return SongTagEditViewModel(path, SongTagUpdater(Dispatchers.Unconfined, editor, ops) { }) { address -> pictures[address] }
    }

    private fun TestScope.editing(vm: SongTagEditViewModel): SongTagEditState.Editing {
        runCurrent()
        return vm.state.value as SongTagEditState.Editing
    }

    @Test
    fun theFormStartsWithWhatTheFileHolds() = runTest(dispatcher) {
        val form = editing(viewModel()).form
        assertEquals("Old", form.title)
        assertEquals("2", form.track)
        assertEquals("1999", form.year)
        assertEquals("", form.genre)
    }

    @Test
    fun saveIsOfferedOnlyOnceSomethingChanged() = runTest(dispatcher) {
        val vm = viewModel()
        val first = editing(vm)
        assertFalse(first.changed)
        vm.edit(first.form.copy(title = "New"))
        assertTrue((vm.state.value as SongTagEditState.Editing).changed)
        vm.edit(first.form)
        assertFalse((vm.state.value as SongTagEditState.Editing).changed)
    }

    @Test
    fun savingWritesTheFileAndReportsIt() = runTest(dispatcher) {
        val vm = viewModel()
        val first = editing(vm)
        vm.edit(first.form.copy(title = " New ", genre = "Jazz"))
        vm.save()
        runCurrent()
        assertEquals(SongTagEditState.Saved(song.path, stored.copy(title = "New", genre = "Jazz")), vm.state.value)
        assertEquals(stored.copy(title = "New", genre = "Jazz"), editor.held[song.readText()])
    }

    @Test
    fun aBadNumberIsMarkedAndNothingIsWritten() = runTest(dispatcher) {
        val vm = viewModel()
        val first = editing(vm)
        vm.edit(first.form.copy(track = "3/12", year = "abc"))
        vm.save()
        runCurrent()
        val state = vm.state.value as SongTagEditState.Editing
        assertEquals(setOf(SongTagField.Track, SongTagField.Year), state.invalid)
        assertEquals("original", song.readText())
        vm.edit(state.form.copy(track = "3"))
        assertTrue((vm.state.value as SongTagEditState.Editing).invalid.isEmpty())
    }

    @Test
    fun aFailedWriteKeepsTheFormAndSaysWhy() = runTest(dispatcher) {
        editor.failWrite = true
        val vm = viewModel()
        val first = editing(vm)
        vm.edit(first.form.copy(title = "New"))
        vm.save()
        runCurrent()
        val state = vm.state.value as SongTagEditState.Editing
        assertEquals(SongTagFailure.CouldNotWrite, state.saveFailure)
        assertFalse(state.saving)
        assertEquals("New", state.form.title)
        assertEquals("original", song.readText())
    }

    @Test
    fun aFileThatIsGoneCannotBeEdited() = runTest(dispatcher) {
        val vm = viewModel(File(song.parentFile, "gone.mp3").path)
        runCurrent()
        assertEquals(SongTagEditState.Unavailable(SongTagFailure.Missing), vm.state.value)
    }

    @Test
    fun chosenPictureIsShownAndEnablesSaveThenIsWritten() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(editing(vm).changed)
        vm.pickCover("content://pic/ok")
        runCurrent()
        val picked = vm.state.value as SongTagEditState.Editing
        assertTrue(picked.changed)
        assertTrue(byteArrayOf(5, 6, 7).contentEquals(picked.cover))
        vm.save()
        runCurrent()
        assertTrue(vm.state.value is SongTagEditState.Saved)
        assertTrue(byteArrayOf(5, 6, 7).contentEquals(editor.covers[song.readText()]))
    }

    @Test
    fun anUnreadableImageIsSaidAndChangesNothing() = runTest(dispatcher) {
        val vm = viewModel()
        editing(vm)
        vm.pickCover("content://pic/broken")
        runCurrent()
        val state = vm.state.value as SongTagEditState.Editing
        assertTrue(state.coverUnreadable)
        assertFalse(state.changed)
        assertEquals(null, state.cover)
    }

    @Test
    fun theFilesOwnCoverIsShownAndCanBeRemoved() = runTest(dispatcher) {
        editor.covers["original"] = byteArrayOf(1, 1)
        val vm = viewModel()
        val first = editing(vm)
        assertTrue(byteArrayOf(1, 1).contentEquals(first.cover))
        assertFalse(first.changed)
        vm.removeCover()
        assertTrue((vm.state.value as SongTagEditState.Editing).changed)
        vm.save()
        runCurrent()
        assertTrue(vm.state.value is SongTagEditState.Saved)
        assertEquals(null, editor.covers[song.readText()])
    }

    @Test
    fun removingACoverJustChosenGoesBackToUnchanged() = runTest(dispatcher) {
        val vm = viewModel()
        editing(vm)
        vm.pickCover("content://pic/ok")
        runCurrent()
        vm.removeCover()
        val state = vm.state.value as SongTagEditState.Editing
        assertFalse(state.changed)
        assertEquals(null, state.cover)
    }
}
