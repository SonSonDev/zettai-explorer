package com.sonson.zettaiexplorer.ui.audio

import com.sonson.zettaiexplorer.data.audio.FakeTagEditor
import com.sonson.zettaiexplorer.data.audio.SongTagBatch
import com.sonson.zettaiexplorer.data.audio.SongTagFailure
import com.sonson.zettaiexplorer.data.audio.SongTagRead
import com.sonson.zettaiexplorer.data.audio.SongTagUpdater
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.BatchField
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
class SongTagBatchViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val editor = FakeTagEditor()
    private lateinit var root: File
    private val pictures = mapOf("content://pic/ok" to byteArrayOf(5, 6, 7))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        root = tmp.newFolder("storage")
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun song(name: String, tags: SongTags): String {
        editor.held["orig-$name"] = tags
        return File(root, "music/$name").apply { parentFile!!.mkdirs(); writeText("orig-$name") }.path
    }

    private fun viewModel(paths: List<String>): SongTagBatchViewModel {
        val ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }))
        val updater = SongTagUpdater(Dispatchers.Unconfined, editor, ops) { }
        return SongTagBatchViewModel(paths, SongTagBatch(updater)) { address -> pictures[address] }
    }

    private fun TestScope.editing(vm: SongTagBatchViewModel): SongTagBatchState.Editing {
        runCurrent()
        return vm.state.value as SongTagBatchState.Editing
    }

    private val one get() = SongTags(title = "Un", artist = "X", album = "Disque", track = 1, year = 2001)

    @Test
    fun sharedValuesStartFilledAndDifferingOnesMixed() = runTest(dispatcher) {
        val a = song("1.mp3", one)
        val b = song("2.mp3", one.copy(title = "Deux", album = "Autre", track = 2))
        val state = editing(viewModel(listOf(a, b)))
        assertEquals(2, state.count)
        assertEquals("2001", state.form.year)
        assertEquals("", state.form.album)
        assertEquals(setOf(BatchField.Album), state.start.mixed)
        assertFalse(state.changed)
    }

    @Test
    fun applyingSetsTheFieldsOnEverySongAndKeepsTheirOwnTitles() = runTest(dispatcher) {
        val a = song("1.mp3", one)
        val b = song("2.mp3", one.copy(title = "Deux", album = "Autre", track = 2))
        val vm = viewModel(listOf(a, b))
        val state = editing(vm)
        vm.edit(state.form.copy(album = "Nouveau", genre = "Jazz"))
        assertTrue((vm.state.value as SongTagBatchState.Editing).changed)
        vm.apply()
        runCurrent()

        val done = vm.state.value as SongTagBatchState.Done
        assertEquals(setOf(a, b), done.saved.keys)
        assertTrue(done.failures.isEmpty())
        val first = (editor.read(File(a)) as SongTagRead.Read).tags
        val second = (editor.read(File(b)) as SongTagRead.Read).tags
        assertEquals(one.copy(album = "Nouveau", genre = "Jazz"), first)
        assertEquals(one.copy(title = "Deux", track = 2, album = "Nouveau", genre = "Jazz"), second)
        assertEquals(first, done.saved.getValue(a))
    }

    @Test
    fun aBadYearIsMarkedAndNothingIsWritten() = runTest(dispatcher) {
        val a = song("1.mp3", one)
        val b = song("2.mp3", one)
        val vm = viewModel(listOf(a, b))
        val state = editing(vm)
        vm.edit(state.form.copy(year = "abc"))
        vm.apply()
        runCurrent()
        assertEquals(setOf(BatchField.Year), (vm.state.value as SongTagBatchState.Editing).invalid)
        assertEquals("orig-1.mp3", File(a).readText())
    }

    @Test
    fun aPictureChosenForTheBatchIsWrittenToEverySong() = runTest(dispatcher) {
        val a = song("1.mp3", one)
        val b = song("2.mp3", one.copy(title = "Deux"))
        val vm = viewModel(listOf(a, b))
        editing(vm)
        vm.pickCover("content://pic/ok")
        runCurrent()
        assertTrue((vm.state.value as SongTagBatchState.Editing).changed)
        vm.apply()
        runCurrent()
        assertTrue(vm.state.value is SongTagBatchState.Done)
        for (path in listOf(a, b)) assertTrue(byteArrayOf(5, 6, 7).contentEquals((editor.read(File(path)) as SongTagRead.Read).cover))
    }

    @Test
    fun songsThatCannotBeReadAreLeftOutAndReportedAtTheEnd() = runTest(dispatcher) {
        val a = song("1.mp3", one)
        val notAudio = File(root, "music/notes.txt").apply { parentFile!!.mkdirs(); writeText("x") }.path
        val vm = viewModel(listOf(a, notAudio))
        val state = editing(vm)
        assertEquals(1, state.count)
        assertEquals(1, state.unreadable)
        vm.edit(state.form.copy(genre = "Jazz"))
        vm.apply()
        runCurrent()
        val done = vm.state.value as SongTagBatchState.Done
        assertEquals(listOf(notAudio), done.failures.map { it.path })
        assertEquals(SongTagFailure.Unsupported, done.failures.single().reason)
    }

    @Test
    fun withNothingEditableThereIsNothingToShow() = runTest(dispatcher) {
        val notAudio = File(root, "music/notes.txt").apply { parentFile!!.mkdirs(); writeText("x") }.path
        val vm = viewModel(listOf(notAudio))
        runCurrent()
        assertEquals(SongTagBatchState.NoSongs, vm.state.value)
    }

    @Test
    fun anUnreadableImageIsSaidAndChangesNothing() = runTest(dispatcher) {
        val vm = viewModel(listOf(song("1.mp3", one), song("2.mp3", one)))
        editing(vm)
        vm.pickCover("content://pic/broken")
        runCurrent()
        val state = vm.state.value as SongTagBatchState.Editing
        assertTrue(state.coverUnreadable)
        assertFalse(state.changed)
    }
}
