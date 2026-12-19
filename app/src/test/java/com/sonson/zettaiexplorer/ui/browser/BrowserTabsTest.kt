package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.rules.FakeSortRuleDao
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.InProcessPasteRunner
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteExecutor
import com.sonson.zettaiexplorer.data.files.PasteJobStore
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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

/** The tabs as the user drives them: a new tab, switching, closing, and Back (the screen's Back handler calls `up()`). */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserTabsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): BrowserViewModel {
        val volumes = FakeVolumes(tmp.root)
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
            volumes = volumes,
            favourites = FavouriteStore(FakeFavouriteDao()),
            tags = TagStore(FakeItemTagDao()),
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
        )
    }

    @Test
    fun aNewTabOpensAtTheStorageRootAndTheFirstTabKeepsItsFolder() {
        File(tmp.root, "docs").mkdirs()
        val vm = viewModel()
        vm.open(File(tmp.root, "docs"))
        vm.newTab()
        assertTrue(vm.state.value.atRoot)
        assertEquals(tmp.root, vm.state.value.dir)
        assertEquals(2, vm.state.value.tabs.size)
        vm.selectTab(0)
        assertFalse(vm.state.value.atRoot)
        assertEquals(File(tmp.root, "docs"), vm.state.value.dir)
    }

    @Test
    fun backAtTheRootOfATabClosesThatTab() {
        val vm = viewModel()
        vm.newTab()
        assertTrue(vm.state.value.hasTabs)
        assertTrue(vm.up())
        assertEquals(1, vm.state.value.tabs.size)
        assertFalse(vm.state.value.hasTabs)
    }

    @Test
    fun backAtTheRootOfTheLastTabLeavesTheExplorer() {
        val vm = viewModel()
        assertFalse(vm.up())
        vm.newTab()
        vm.up()
        assertFalse("one tab left: Back is not handled", vm.up())
    }

    @Test
    fun backInAFolderClimbsBeforeItClosesTheTab() {
        File(tmp.root, "a").mkdirs()
        val vm = viewModel()
        vm.newTab()
        vm.openType(TypeFilter.Images)
        assertTrue(vm.up())
        assertTrue(vm.state.value.atRoot)
        assertEquals(2, vm.state.value.tabs.size)
        assertTrue(vm.up())
        assertEquals(1, vm.state.value.tabs.size)
    }

    @Test
    fun theClipboardFollowsTheUserAcrossTabs() {
        val f = File(tmp.root, "f.txt").apply { writeText("x") }
        val vm = viewModel()
        vm.open(tmp.root)
        vm.toggleSelection(f.path)
        vm.copy()
        vm.newTab()
        assertEquals(listOf(f.path), vm.state.value.clipboard?.paths)
        vm.selectTab(0)
        assertEquals(listOf(f.path), vm.state.value.clipboard?.paths)
    }
}
