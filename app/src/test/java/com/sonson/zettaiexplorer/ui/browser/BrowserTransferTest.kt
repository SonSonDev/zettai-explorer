package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.InProcessPasteRunner
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteExecutor
import com.sonson.zettaiexplorer.data.files.PasteJobStore
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.rules.FakeSortRuleDao
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** "Move to" and "Copy to" of the selection bar: the picker chooses the folder, the explorer's paste does the work. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserTransferTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): BrowserViewModel {
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }))
        val tracker = OperationTracker()
        val store = PasteJobStore(File(jobsDir, "jobs"))
        return BrowserViewModel(
            source = FileSource(Dispatchers.Unconfined),
            operations = operations,
            operationScope = CoroutineScope(Dispatchers.Unconfined),
            startRoot = tmp.root,
            runner = InProcessPasteRunner(PasteExecutor(operations, store, tracker), store, tracker),
            tracker = tracker,
            volumes = FakeVolumes(tmp.root),
            favourites = FavouriteStore(FakeFavouriteDao()),
            tags = TagStore(FakeItemTagDao()),
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
        )
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun folder(path: String) = File(tmp.root, path).apply { mkdirs() }

    private fun pick(vm: BrowserViewModel, mode: ClipboardMode, destination: File, selected: List<File>) {
        vm.open(tmp.root)
        selected.forEach { vm.toggleSelection(it.path) }
        vm.requestTransfer(mode)
        vm.pickerOpen(destination)
        vm.confirmTransfer()
    }

    @Test
    fun movingToAFolderMovesTheSelectionAndLeavesTheClipboardAlone() {
        val a = file("a.txt")
        val target = folder("Target")
        val vm = viewModel()

        pick(vm, ClipboardMode.Cut, target, listOf(a))

        assertTrue(File(target, "a.txt").exists())
        assertFalse(a.exists())
        assertNull(vm.state.value.clipboard)
        assertTrue(vm.state.value.selection.isEmpty())
        assertNull(vm.state.value.transfer)
    }

    @Test
    fun copyingToAFolderKeepsTheOriginal() {
        val a = file("a.txt")
        val target = folder("Target")
        val vm = viewModel()

        pick(vm, ClipboardMode.Copy, target, listOf(a))

        assertTrue(File(target, "a.txt").exists())
        assertTrue(a.exists())
    }

    @Test
    fun theRequestOpensThePickerAndCancelClosesIt() {
        val a = file("a.txt")
        val vm = viewModel()
        vm.toggleSelection(a.path)

        vm.requestTransfer(ClipboardMode.Cut)
        assertEquals(ClipboardMode.Cut, vm.state.value.transfer)
        assertNotNull(vm.state.value.picker)

        vm.cancelTransfer()
        assertNull(vm.state.value.transfer)
        assertNull(vm.state.value.picker)
        assertEquals(setOf(a.path), vm.state.value.selection)
    }

    @Test
    fun aFolderIsNeverSentIntoItself() {
        val top = folder("Top")
        val inner = folder("Top/Inner")
        val vm = viewModel()

        pick(vm, ClipboardMode.Cut, inner, listOf(top))

        assertTrue(top.exists())
        assertFalse(File(inner, "Top").exists())
    }

    @Test
    fun movingIntoTheFolderAnItemLiesInSaysSoAndChangesNothing() = runBlocking {
        val a = file("Here/a.txt")
        val vm = viewModel()
        val seen = mutableListOf<BrowserEvent>()
        val job = CoroutineScope(Dispatchers.Unconfined).launch { vm.events.collect { seen += it } }

        pick(vm, ClipboardMode.Cut, a.parentFile!!, listOf(a))

        assertTrue(a.exists())
        assertTrue(seen.any { it is BrowserEvent.AlreadyThere })
        job.cancel()
    }
}
