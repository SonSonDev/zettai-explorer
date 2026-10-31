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

/** "Folder" in the selection bar of a list of results: opens the folder of the selected item. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserShowFolderTest {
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

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    @Test
    fun aTypeViewResultOpensItsFolderWithTheFileSelected() {
        val target = file("Trips/deep/a.jpg")
        file("b.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        vm.toggleSelection(target.path)

        vm.showInFolder()

        val state = vm.state.value
        assertEquals(target.parentFile, state.dir)
        assertFalse(state.inResults)
        assertEquals(setOf(target.path), state.selection)
        assertEquals(listOf("a.jpg"), (state.listing as? Listing.Content)?.entries?.map { it.name })
    }

    @Test
    fun severalSelectedItemsOrNoneDoNothing() {
        val a = file("A/a.jpg")
        val b = file("B/b.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)

        vm.showInFolder()
        vm.toggleSelection(a.path)
        vm.toggleSelection(b.path)
        vm.showInFolder()

        assertTrue(vm.state.value.inTypeView)
        assertEquals(setOf(a.path, b.path), vm.state.value.selection)
    }

    @Test
    fun aFavouriteWhoseFolderIsGoneDoesNothing() {
        val vm = viewModel()
        vm.openFavourites()
        vm.toggleSelection(File(tmp.root, "gone/x.jpg").path)

        vm.showInFolder()

        assertTrue(vm.state.value.favouritesView)
    }
}
