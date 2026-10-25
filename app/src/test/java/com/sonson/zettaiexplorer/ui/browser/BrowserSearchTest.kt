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

/** The search field of the explorer. Time is virtual: the 250 ms wait after a keystroke is advanced by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserSearchTest {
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

    private fun names(vm: BrowserViewModel) = (vm.state.value.listing as? Listing.Content)?.entries?.map { it.name }.orEmpty()

    /** Types [text] and lets the 250 ms wait elapse. */
    private fun search(vm: BrowserViewModel, text: String) {
        vm.setQuery(text)
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun openingTheSearchChangesNothingUntilSomethingIsTyped() {
        file("a.txt")
        val vm = viewModel()

        vm.openSearch()

        assertTrue(vm.state.value.searchOpen)
        assertFalse(vm.state.value.searchActive)
        assertEquals(listOf("a.txt"), names(vm))
    }

    @Test
    fun theTypedTextIsKeptAtOnceButTheScanWaitsForTheLastKeystroke() {
        file("holiday.jpg")
        file("report.pdf")
        val vm = viewModel()
        vm.openSearch()

        vm.setQuery("holiday")
        assertEquals("holiday", vm.state.value.query)
        dispatcher.scheduler.advanceTimeBy(249)
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("holiday.jpg", "report.pdf"), names(vm).sorted()) // still the folder

        dispatcher.scheduler.advanceTimeBy(1)
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("holiday.jpg"), names(vm))
    }

    @Test
    fun aNewKeystrokeCancelsThePreviousWait() {
        file("holiday.jpg")
        file("apple.txt")
        val vm = viewModel()
        vm.openSearch()

        vm.setQuery("a")
        dispatcher.scheduler.advanceTimeBy(100)
        dispatcher.scheduler.runCurrent()
        vm.setQuery("holiday")
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf("holiday.jpg"), names(vm))
    }

    @Test
    fun theSearchLooksInTheCurrentFolderAndBelowOnly() {
        file("holiday-top.jpg")
        file("Trips/holiday-inside.jpg")
        file("Trips/deep/holiday-deeper.jpg")
        val vm = viewModel()
        vm.open(File(tmp.root, "Trips"))
        vm.openSearch()

        search(vm, "holiday")

        assertEquals(listOf("holiday-deeper.jpg", "holiday-inside.jpg"), names(vm).sorted())
    }

    @Test
    fun aSearchFromTheRootCoversTheWholeVolume() {
        file("holiday-top.jpg")
        file("Trips/holiday-inside.jpg")
        val vm = viewModel()
        vm.openSearch()

        search(vm, "holiday")

        assertEquals(listOf("holiday-inside.jpg", "holiday-top.jpg"), names(vm).sorted())
        assertTrue(vm.state.value.searchActive)
    }

    @Test
    fun theMatchIgnoresCaseAndAccents() {
        file("Été 2024.jpg")
        file("other.txt")
        val vm = viewModel()
        vm.openSearch()

        search(vm, "ETE")

        assertEquals(listOf("Été 2024.jpg"), names(vm))
    }

    @Test
    fun clearingTheTextShowsTheFolderAgainAtOnce() {
        file("holiday.jpg")
        file("report.pdf")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "holiday")

        vm.setQuery("")
        dispatcher.scheduler.runCurrent() // no 250 ms wait for empty text

        assertFalse(vm.state.value.searchActive)
        assertEquals(listOf("holiday.jpg", "report.pdf"), names(vm).sorted())
    }

    @Test
    fun aSearchWithNoMatchShowsTheEmptyState() {
        file("report.pdf")
        val vm = viewModel()
        vm.openSearch()

        search(vm, "zzz")

        assertEquals(Listing.Empty, vm.state.value.listing)
        assertFalse(vm.state.value.scanning)
    }

    @Test
    fun backClosesTheSearchAndShowsTheFolderAgain() {
        file("holiday.jpg")
        file("report.pdf")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "holiday")

        assertTrue(vm.up())

        assertFalse(vm.state.value.searchOpen)
        assertEquals("", vm.state.value.query)
        assertEquals(listOf("holiday.jpg", "report.pdf"), names(vm).sorted())
    }

    @Test
    fun backLeavesTheSelectionBeforeTheSearch() {
        file("holiday.jpg")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "holiday")
        vm.toggleSelection(File(tmp.root, "holiday.jpg").path)

        vm.up()
        assertTrue(vm.state.value.searchOpen)
        assertFalse(vm.state.value.selecting)

        vm.up()
        assertFalse(vm.state.value.searchOpen)
    }

    @Test
    fun nothingCanBePastedIntoSearchResults() {
        file("src/holiday.jpg")
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/holiday.jpg").path)
        vm.copy()
        vm.open(tmp.root)
        assertTrue(vm.canPaste())

        vm.openSearch()
        search(vm, "holiday")

        assertFalse(vm.canPaste())
    }

    @Test
    fun openingAFolderFromTheResultsEndsTheSearch() {
        file("Trips/holiday.jpg")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "trips")

        vm.open(File(tmp.root, "Trips"))

        assertFalse(vm.state.value.searchOpen)
        assertEquals("", vm.state.value.query)
        assertEquals(listOf("holiday.jpg"), names(vm))
    }

    @Test
    fun insideATypeViewTheSearchFiltersThatTypeOnly() {
        file("holiday.jpg")
        file("holiday.pdf")
        file("Trips/holiday-beach.png")
        file("other.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)

        vm.openSearch()
        search(vm, "holiday")

        assertEquals(listOf("holiday-beach.png", "holiday.jpg"), names(vm).sorted())
        assertTrue(vm.state.value.inTypeView)
    }

    @Test
    fun closingTheSearchInsideATypeViewKeepsTheTypeView() {
        file("holiday.jpg")
        file("other.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        vm.openSearch()
        search(vm, "holiday")

        vm.up()

        assertTrue(vm.state.value.inTypeView)
        assertFalse(vm.state.value.searchOpen)
        assertEquals(listOf("holiday.jpg", "other.jpg"), names(vm).sorted())
    }

    @Test
    fun theHiddenToggleRescansTheSearch() {
        file("holiday.jpg")
        file(".holiday-hidden.jpg")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "holiday")
        assertEquals(listOf("holiday.jpg"), names(vm))

        vm.toggleHidden()

        assertEquals(listOf(".holiday-hidden.jpg", "holiday.jpg"), names(vm).sorted())
    }

    @Test
    fun deletingFromTheResultsRemovesTheFileFromThem() {
        val a = file("Trips/holiday-a.jpg")
        file("Trips/holiday-b.jpg")
        val vm = viewModel()
        vm.openSearch()
        search(vm, "holiday")

        vm.toggleSelection(a.path)
        vm.requestDelete()
        vm.deleteSelection()

        assertEquals(listOf("holiday-b.jpg"), names(vm))
        assertTrue(vm.state.value.searchActive)
    }
}
