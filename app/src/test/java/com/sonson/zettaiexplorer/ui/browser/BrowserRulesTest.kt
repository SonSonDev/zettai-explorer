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
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Saving a search as a rule, and the move a confirmed rule hands to the explorer. */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserRulesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }
    private val ruleStore = RuleStore(FakeSortRuleDao())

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
            rules = ruleStore,
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
        )
    }

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun search(vm: BrowserViewModel, text: String) {
        vm.openSearch()
        vm.setQuery(text)
        dispatcher.scheduler.advanceTimeBy(250)
        dispatcher.scheduler.runCurrent()
    }

    private fun savedRules() = runBlocking { ruleStore.rules.first() }

    @Test
    fun theDialogOpensOnlyForAnActiveSearchWithTheQueryAsName() {
        val vm = viewModel()
        vm.openSearch()
        vm.openRuleDialog()
        assertNull(vm.state.value.ruleDraft)

        search(vm, "invoice")
        vm.openRuleDialog()

        assertEquals("invoice", vm.state.value.ruleDraft?.name)
    }

    @Test
    fun aSavedRuleKeepsTheQueryTheFolderSearchedAndAnAbsoluteDestination() {
        file("Download/invoice.pdf")
        val vm = viewModel()
        vm.open(File(tmp.root, "Download"))
        search(vm, "invoice")
        vm.openRuleDialog()
        vm.setRuleName("Invoices")
        vm.setRuleDestination("Documents/Invoices")

        vm.confirmRule()

        val rule = savedRules().single()
        assertEquals("Invoices", rule.name)
        assertEquals("invoice", rule.query)
        assertNull(rule.type)
        assertEquals(File(tmp.root, "Download").path, rule.scope)
        assertEquals(File(File(tmp.root, "Documents"), "Invoices").path, rule.destination)
        assertNull(vm.state.value.ruleDraft)
    }

    @Test
    fun aRuleSavedInATypeViewHasATypeAndNoFolder() {
        file("a-invoice.pdf")
        val vm = viewModel()
        vm.openType(TypeFilter.Pdf)
        search(vm, "invoice")
        vm.openRuleDialog()
        vm.setRuleDestination("Invoices")

        vm.confirmRule()

        val rule = savedRules().single()
        assertEquals(TypeFilter.Pdf, rule.type)
        assertNull(rule.scope)
    }

    @Test
    fun aBadDestinationKeepsTheDialogOpenWithTheProblem() {
        file("invoice.pdf")
        val vm = viewModel()
        search(vm, "invoice")
        vm.openRuleDialog()
        vm.setRuleDestination("../outside")

        vm.confirmRule()

        assertEquals(NameProblem.ReservedDots, vm.state.value.ruleDraft?.problem)
        assertTrue(savedRules().isEmpty())
    }

    @Test
    fun dismissingTheDialogSavesNothing() {
        file("invoice.pdf")
        val vm = viewModel()
        search(vm, "invoice")
        vm.openRuleDialog()
        vm.setRuleDestination("Invoices")

        vm.dismissRule()

        assertNull(vm.state.value.ruleDraft)
        assertTrue(savedRules().isEmpty())
    }

    @Test
    fun movingIntoAMissingFolderCreatesItAndMovesTheFiles() {
        val a = file("Download/invoice.pdf")
        val destination = File(tmp.root, "Documents/Invoices")
        val vm = viewModel()

        vm.moveInto(listOf(a.path), destination)

        assertTrue(File(destination, "invoice.pdf").exists())
        assertFalse(a.exists())
    }

    @Test
    fun aDestinationThatIsAFileIsRefusedAndNothingMoves() = runBlocking {
        val a = file("Download/invoice.pdf")
        val blocker = file("Documents")
        val vm = viewModel()
        val seen = mutableListOf<BrowserEvent>()
        val job = CoroutineScope(Dispatchers.Unconfined).launch { vm.events.collect { seen += it } }

        vm.moveInto(listOf(a.path), blocker)

        assertTrue(a.exists())
        assertTrue(seen.any { it is BrowserEvent.DestinationUnavailable })
        job.cancel()
    }
}
