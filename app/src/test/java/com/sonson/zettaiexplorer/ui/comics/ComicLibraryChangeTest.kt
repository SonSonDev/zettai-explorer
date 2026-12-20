package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SectionFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ComicLibraryChangeTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val root = "/storage/emulated/0/Comics"
    private val comics = listOf(IndexedComic("$root/a.cbz", 10, 1), IndexedComic("$root/b.cbz", 20, 2), IndexedComic("/vault/c.cbz", 30, 3))
    private val trashed = mutableListOf<List<String>>()
    private val erased = mutableListOf<List<String>>()
    private val renamed = mutableListOf<Pair<String, String>>()
    private val rescanned = mutableListOf<List<String>>()
    private var renameResult: RenameResult = RenameResult.Renamed("$root/new.cbz")

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ComicLibraryViewModel(
        index = object : ComicIndex { override suspend fun all() = comics },
        folders = flowOf(SectionFolders()),
        exclusions = flowOf(emptyList()),
        sort = flowOf(ComicSort.Name),
        saveSort = {},
        shortTitles = flowOf(false),
        saveShortTitles = {},
        progress = flowOf(emptyMap()),
        tags = flowOf(emptyMap()),
        addTag = { _, _ -> },
        removeTag = { _, _ -> },
        readFileTags = { emptyList() },
        io = dispatcher,
        exists = { true },
        renameFile = { path, name -> renamed += path to name; renameResult },
        trashFiles = { trashed += it },
        eraseFiles = { erased += it },
        rescan = { rescanned += it },
        inVault = { it.startsWith("/vault/") },
    ).also { it.refresh() }

    private fun content(vm: ComicLibraryViewModel) = vm.state.value as ComicLibraryState.Content

    @Test fun `renaming one comic asks for its name and ends with a refresh`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.requestRename()
        assertEquals("a.cbz", content(vm).rename?.originalName)
        vm.setRenameText("new.cbz")
        vm.confirmRename()
        assertEquals(listOf("$root/a.cbz" to "new.cbz"), renamed)
        assertNull(content(vm).rename)
        assertTrue(content(vm).selection.isEmpty())
        assertEquals(listOf(listOf("$root/a.cbz", "$root/new.cbz")), rescanned)
    }

    @Test fun `a taken name keeps the dialog open with the problem`() = runTest(dispatcher) {
        renameResult = RenameResult.Invalid(NameProblem.Taken)
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.requestRename()
        vm.setRenameText("b.cbz")
        vm.confirmRename()
        assertEquals(NameProblem.Taken, content(vm).rename?.problem)
    }

    @Test fun `an unchanged or invalid name is never sent`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.requestRename()
        vm.confirmRename()
        vm.setRenameText("a/b.cbz")
        vm.confirmRename()
        assertTrue(renamed.isEmpty())
    }

    @Test fun `a failed rename tells the user once and closes the dialog`() = runTest(dispatcher) {
        renameResult = RenameResult.Failed
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.requestRename()
        vm.setRenameText("x.cbz")
        vm.confirmRename()
        assertNull(content(vm).rename)
        assertEquals(ComicLibraryEvent.RenameFailed, vm.events.first())
    }

    @Test fun `deleting asks first, then trashes the picked comics and says how many`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.toggleSelection("$root/b.cbz")
        vm.requestDelete()
        assertTrue(content(vm).confirmDelete)
        assertEquals(30L, vm.pickedSize())
        assertTrue(trashed.isEmpty())
        vm.confirmDelete()
        assertEquals(listOf(listOf("$root/a.cbz", "$root/b.cbz")), trashed)
        assertEquals(ComicLibraryEvent.Trashed(2), vm.events.first())
        assertTrue(content(vm).selection.isEmpty())
    }

    @Test fun `dismissing the question trashes nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.requestDelete()
        vm.dismissDelete()
        assertTrue(trashed.isEmpty())
        assertEquals(false, content(vm).confirmDelete)
    }

    @Test fun `a comic of the vault cannot be renamed from the wall`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("/vault/c.cbz")
        assertEquals(false, content(vm).changeable)
        vm.requestRename()
        assertNull(content(vm).rename)
    }

    @Test fun `a comic of the vault is deleted for good, never trashed, after asking`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("/vault/c.cbz")
        vm.requestDelete()
        assertTrue(content(vm).confirmDelete)
        assertEquals(1, content(vm).pickedInVault)
        vm.confirmDelete()
        assertEquals(listOf(listOf("/vault/c.cbz")), erased)
        assertTrue(trashed.isEmpty())
        assertEquals(ComicLibraryEvent.Erased(1), vm.events.first())
    }

    @Test fun `a mixed pick trashes the comics outside the vault and erases those inside`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/a.cbz")
        vm.toggleSelection("/vault/c.cbz")
        vm.requestDelete()
        vm.confirmDelete()
        assertEquals(listOf(listOf("$root/a.cbz")), trashed)
        assertEquals(listOf(listOf("/vault/c.cbz")), erased)
    }

    @Test fun `the batch rename page gets the picked comics in the order of the wall`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.toggleSelection("$root/b.cbz")
        vm.toggleSelection("$root/a.cbz")
        val entries = vm.pickedEntries()
        assertEquals(listOf("a.cbz", "b.cbz"), entries.map { it.name })
        assertEquals(FileType.Comic, entries.first().type)
    }
}
