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

/** The tag dialog effects, tags following their file, and the "#tag" search. Time is virtual for the 250 ms wait. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserTagsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }
    private val tagStore = TagStore(FakeItemTagDao())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): BrowserViewModel {
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = tagStore::moved)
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
            tags = tagStore,
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
        )
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun names(vm: BrowserViewModel) = (vm.state.value.listing as? Listing.Content)?.entries?.map { it.name }.orEmpty()

    private fun tag(vm: BrowserViewModel, name: String, vararg files: File) {
        files.forEach { vm.toggleSelection(it.path) }
        vm.openTagDialog()
        vm.createTag(name)
        vm.closeTagDialog()
    }

    private fun search(vm: BrowserViewModel, text: String) {
        vm.openSearch()
        vm.setQuery(text)
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun theDialogOpensOnlyWithASelectionAndClosingLeavesSelectionMode() {
        val a = file("a.jpg")
        val vm = viewModel()

        vm.openTagDialog()
        assertFalse(vm.state.value.tagging)

        vm.toggleSelection(a.path)
        vm.openTagDialog()
        assertTrue(vm.state.value.tagging)

        vm.closeTagDialog()
        assertFalse(vm.state.value.tagging)
        assertFalse(vm.state.value.selecting)
    }

    @Test
    fun aTypedTagGoesOnTheWholeSelection() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()

        tag(vm, "voyage", a, b)

        assertEquals(listOf("voyage"), vm.state.value.tags[a.path])
        assertEquals(listOf("voyage"), vm.state.value.tags[b.path])
        assertEquals(listOf("voyage"), vm.state.value.allTags)
    }

    @Test
    fun tappingATagTheWholeSelectionHasRemovesItAndOtherwiseAddsIt() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        tag(vm, "voyage", a)

        vm.toggleSelection(a.path)
        vm.toggleSelection(b.path)
        vm.openTagDialog()
        vm.toggleTag("voyage") // only a had it: b gets it
        assertEquals(listOf("voyage"), vm.state.value.tags[b.path])

        vm.toggleTag("voyage") // both have it now: both lose it
        assertEquals(emptyMap<String, List<String>>(), vm.state.value.tags)
    }

    @Test
    fun aRenamedFileKeepsItsTags() {
        val a = file("a.jpg")
        val vm = viewModel()
        tag(vm, "voyage", a)
        vm.toggleSelection(a.path)
        vm.requestRename()
        vm.setRenameText("b.jpg")

        vm.confirmRename()

        assertEquals(setOf(File(tmp.root, "b.jpg").path), vm.state.value.tags.keys)
    }

    @Test
    fun aTagSearchListsTheTaggedItemsFromTheFolderAndBelow() {
        val a = file("Trips/a.jpg")
        file("Trips/b.jpg")
        val top = file("top.jpg")
        val vm = viewModel()
        tag(vm, "voyage", a, top)

        search(vm, "#voyage")

        assertEquals(listOf("a.jpg", "top.jpg"), names(vm).sorted())
        assertTrue(vm.state.value.searchActive)
        assertFalse(vm.state.value.scanning)
    }

    @Test
    fun aTagSearchCombinesWithWordsOfTheName() {
        val a = file("holiday.jpg")
        val b = file("report.pdf")
        val vm = viewModel()
        tag(vm, "voyage", a, b)

        search(vm, "#voyage holi")

        assertEquals(listOf("holiday.jpg"), names(vm))
    }

    @Test
    fun aTagOnAFileThatIsGoneIsNotListed() {
        val a = file("a.jpg")
        val vm = viewModel()
        tag(vm, "voyage", a)
        a.delete()

        search(vm, "#voyage")

        assertEquals(Listing.Empty, vm.state.value.listing)
    }

    @Test
    fun insideATypeViewOnlyFilesOfThatTypeAreListed() {
        val photo = file("a.jpg")
        val doc = file("b.pdf")
        val vm = viewModel()
        tag(vm, "voyage", photo, doc)
        vm.openType(TypeFilter.Images)

        search(vm, "#voyage")

        assertEquals(listOf("a.jpg"), names(vm))
    }

    @Test
    fun theResultsFollowTagChangesMadeWhileTheyAreShown() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        tag(vm, "voyage", a, b)
        search(vm, "#voyage")
        assertEquals(listOf("a.jpg", "b.jpg"), names(vm).sorted())

        vm.toggleSelection(b.path)
        vm.openTagDialog()
        vm.toggleTag("voyage") // b loses the tag and leaves the list
        assertEquals(listOf("a.jpg"), names(vm))
    }
}
