package com.sonson.zettaiexplorer.ui.archive

import com.sonson.zettaiexplorer.data.archive.ArchiveJob
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveViewModelTest {
    @get:Rule
    val temp = TemporaryFolder()

    private class FakeRunner(val tracker: ArchiveTracker) : ArchiveRunner {
        val started = mutableListOf<ArchiveJob>()
        override fun start(job: ArchiveJob) {
            started += job
            tracker.started(job.kind)
        }

        override fun cancel() = tracker.clear()
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(runner: ArchiveRunner, tracker: ArchiveTracker): ArchiveViewModel {
        val file = File(temp.root, "photos.zip")
        ZipOutputStream(file.outputStream()).use { zip ->
            for (name in listOf("readme.txt", "trip/a.jpg", "trip/day2/b.jpg")) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(1)
                zip.closeEntry()
            }
        }
        return ArchiveViewModel(file, runner, tracker, Dispatchers.Unconfined)
    }

    @Test
    fun browsesFoldersAndBackClimbsThenLeaves() {
        val tracker = ArchiveTracker()
        val vm = viewModel(FakeRunner(tracker), tracker)
        assertEquals(listOf("trip", "readme.txt"), vm.state.value.rows.map { it.name })
        vm.open(vm.state.value.rows.first())
        assertEquals("trip", vm.state.value.dir)
        vm.open(vm.state.value.rows.first())
        assertEquals("trip/day2", vm.state.value.dir)
        assertTrue(vm.back())
        assertEquals("trip", vm.state.value.dir)
        assertTrue(vm.back())
        assertEquals("", vm.state.value.dir)
        assertFalse(vm.back())
    }

    @Test
    fun backLeavesTheSelectionFirst() {
        val tracker = ArchiveTracker()
        val vm = viewModel(FakeRunner(tracker), tracker)
        vm.toggleSelection("readme.txt")
        assertTrue(vm.state.value.selecting)
        assertTrue(vm.back())
        assertFalse(vm.state.value.selecting)
        assertFalse(vm.back())
    }

    @Test
    fun extractsTheSelectionNextToTheArchive() {
        val tracker = ArchiveTracker()
        val runner = FakeRunner(tracker)
        val vm = viewModel(runner, tracker)
        vm.toggleSelection("trip")
        vm.extract(all = false)
        val job = runner.started.single()
        assertEquals(ArchiveKind.Extract, job.kind)
        assertEquals(listOf("trip"), job.sources)
        assertEquals("photos", job.name)
        assertEquals(temp.root.path, job.destinationParent)
        assertFalse(vm.state.value.selecting)
        assertTrue(vm.state.value.working)
    }

    @Test
    fun extractAllSendsNoSelectionAndASecondJobWaits() {
        val tracker = ArchiveTracker()
        val runner = FakeRunner(tracker)
        val vm = viewModel(runner, tracker)
        vm.extract(all = true)
        vm.extract(all = true)
        assertEquals(1, runner.started.size)
        assertEquals(emptyList<String>(), runner.started.single().sources)
    }

    @Test
    fun anUnreadableFileIsFlagged() {
        val tracker = ArchiveTracker()
        val bad = temp.newFile("bad.zip").also { it.writeText("nope") }
        val vm = ArchiveViewModel(bad, FakeRunner(tracker), tracker, Dispatchers.Unconfined)
        assertTrue(vm.state.value.unreadable)
        assertFalse(vm.state.value.loading)
    }
}
