package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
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

/** The star button, the Favourites view and what happens to a star when its file moves or disappears. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserFavouritesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }
    private val favourites = FavouriteStore(FakeFavouriteDao())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): BrowserViewModel {
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = favourites::moved)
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
            favourites = favourites,
            tags = TagStore(FakeItemTagDao()),
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
        )
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun entries(vm: BrowserViewModel) = (vm.state.value.listing as? Listing.Content)?.entries.orEmpty()

    private fun star(vm: BrowserViewModel, vararg files: File) {
        files.forEach { vm.toggleSelection(it.path) }
        vm.toggleFavourite()
    }

    @Test
    fun theStarButtonStarsTheSelectionAndLeavesSelectionMode() {
        val a = file("a.jpg")
        val vm = viewModel()

        star(vm, a)

        assertEquals(setOf(a.path), vm.state.value.favourites)
        assertFalse(vm.state.value.selecting)
    }

    @Test
    fun theStarButtonRemovesTheStarsWhenEverythingSelectedHasOne() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        star(vm, a, b)

        vm.toggleSelection(a.path)
        vm.toggleSelection(b.path)
        assertTrue(vm.state.value.selectionStarred)
        vm.toggleFavourite()

        assertEquals(emptySet<String>(), vm.state.value.favourites)
    }

    @Test
    fun aMixedSelectionIsStarredEntirely() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        star(vm, a)

        star(vm, a, b)

        assertEquals(setOf(a.path, b.path), vm.state.value.favourites)
    }

    @Test
    fun theFavouritesViewListsFilesAndFoldersFromAnywhere() {
        val photo = file("Trips/holiday.jpg")
        val folder = File(tmp.root, "Docs").apply { mkdirs() }
        file("other.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "Trips"))
        star(vm, photo)
        vm.open(tmp.root)
        star(vm, folder)

        vm.openFavourites()

        assertEquals(setOf("holiday.jpg", "Docs"), entries(vm).map { it.name }.toSet())
        assertTrue(vm.state.value.favouritesView)
        assertFalse(vm.canPaste())
    }

    @Test
    fun aFavouriteWhoseFileIsGoneIsListedAsMissingAndKept() {
        val a = file("a.jpg")
        val vm = viewModel()
        star(vm, a)
        a.delete()

        vm.openFavourites()

        assertEquals(listOf(true), entries(vm).map { it.missing })
        assertEquals(setOf(a.path), vm.state.value.favourites)
    }

    @Test
    fun removingAMissingFavouriteDropsItFromTheView() {
        val a = file("a.jpg")
        val vm = viewModel()
        star(vm, a)
        a.delete()
        vm.openFavourites()

        vm.removeFavourite(a.path)

        assertEquals(Listing.Empty, vm.state.value.listing)
    }

    @Test
    fun aRenamedFileKeepsItsStar() {
        val a = file("a.jpg")
        val vm = viewModel()
        star(vm, a)
        vm.toggleSelection(a.path)
        vm.requestRename()
        vm.setRenameText("b.jpg")

        vm.confirmRename()

        assertEquals(setOf(File(tmp.root, "b.jpg").path), vm.state.value.favourites)
    }

    @Test
    fun unstarringInTheViewRemovesTheRow() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        star(vm, a, b)
        vm.openFavourites()

        vm.toggleSelection(a.path)
        vm.toggleFavourite()

        assertEquals(listOf("b.jpg"), entries(vm).map { it.name })
    }

    @Test
    fun aSearchNarrowsTheFavouritesByName() {
        val a = file("holiday.jpg")
        val b = file("report.pdf")
        val vm = viewModel()
        star(vm, a, b)
        vm.openFavourites()
        vm.openSearch()

        vm.setQuery("holi")
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf("holiday.jpg"), entries(vm).map { it.name })
        assertTrue(vm.state.value.favouritesView)
    }

    @Test
    fun backLeavesTheFavouritesView() {
        val vm = viewModel()
        vm.openFavourites()

        assertFalse(vm.up()) // the page is left by the navigation
        vm.leaveResults()

        assertFalse(vm.state.value.favouritesView)
        assertEquals(tmp.root, vm.state.value.dir)
    }
}
