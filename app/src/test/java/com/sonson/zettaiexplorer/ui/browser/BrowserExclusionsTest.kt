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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Excluded folders in the explorer: the type shortcuts and the search skip them, browsing does not. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserExclusionsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }
    private val exclusions = ExclusionStore(FakeExcludedFolderDao())
    private val tags = TagStore(FakeItemTagDao())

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
            tags = tags,
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = exclusions,
            io = Dispatchers.Unconfined,
        )
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun names(vm: BrowserViewModel) = (vm.state.value.listing as? Listing.Content)?.entries?.map { it.name }.orEmpty().sorted()

    private fun exclude(vararg paths: String) = runBlocking { paths.forEach { exclusions.add(File(tmp.root, it).path) } }

    private fun search(vm: BrowserViewModel, text: String) {
        vm.openSearch()
        vm.setQuery(text)
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun aTypeShortcutSkipsAnExcludedFolder() {
        file("a.jpg")
        file("Cache/b.jpg")
        exclude("Cache")
        val vm = viewModel()

        vm.openType(TypeFilter.Images)

        assertEquals(listOf("a.jpg"), names(vm))
    }

    @Test
    fun browsingAnExcludedFolderStillListsIt() {
        file("Cache/b.jpg")
        exclude("Cache")
        val vm = viewModel()

        vm.open(File(tmp.root, "Cache"))

        assertEquals(listOf("b.jpg"), names(vm))
    }

    @Test
    fun aNameSearchSkipsTheExcludedFolderButNotFromInsideIt() {
        file("holiday-a.txt")
        file("Cache/holiday-b.txt")
        exclude("Cache")
        val vm = viewModel()

        search(vm, "holiday")
        assertEquals(listOf("holiday-a.txt"), names(vm))

        vm.closeSearch()
        vm.open(File(tmp.root, "Cache"))
        search(vm, "holiday")
        assertEquals(listOf("holiday-b.txt"), names(vm))
    }

    @Test
    fun aTagSearchSkipsTheExcludedFolder() = runBlocking {
        val a = file("a.jpg")
        val b = file("Cache/b.jpg")
        tags.add(listOf(a.path, b.path), "voyage")
        exclude("Cache")
        val vm = viewModel()

        search(vm, "#voyage")

        assertEquals(listOf("a.jpg"), names(vm))
    }

    @Test
    fun excludingAFolderWhileAShortcutIsShownRefreshesIt() = runBlocking {
        file("a.jpg")
        file("Cache/b.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        assertEquals(listOf("a.jpg", "b.jpg"), names(vm))

        exclusions.add(File(tmp.root, "Cache").path)

        assertEquals(listOf("a.jpg"), names(vm))
    }

    @Test
    fun removingAnExclusionBringsTheFilesBack() = runBlocking {
        file("a.jpg")
        file("Cache/b.jpg")
        exclude("Cache")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        assertEquals(listOf("a.jpg"), names(vm))

        exclusions.remove(File(tmp.root, "Cache").path)

        assertEquals(listOf("a.jpg", "b.jpg"), names(vm))
    }
}
