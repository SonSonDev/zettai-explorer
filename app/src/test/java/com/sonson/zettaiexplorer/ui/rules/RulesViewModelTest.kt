package com.sonson.zettaiexplorer.ui.rules

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.rules.FakeSortRuleDao
import com.sonson.zettaiexplorer.data.rules.RuleRunner
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The rules list, the preview of a run and the deletion of a rule. */
@OptIn(ExperimentalCoroutinesApi::class)
class RulesViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val store = RuleStore(FakeSortRuleDao())

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(tracker: OperationTracker = OperationTracker()) = RulesViewModel(
        store = store,
        runner = RuleRunner(FileSource(Dispatchers.Unconfined), TagStore(FakeItemTagDao()), ExclusionStore(FakeExcludedFolderDao())),
        volumes = FakeVolumes(tmp.root),
        tracker = tracker,
        operationScope = CoroutineScope(Dispatchers.Unconfined),
        io = Dispatchers.Unconfined,
    )

    private fun file(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun rule(name: String = "Invoices", query: String = "invoice") =
        SortRule(name = name, query = query, type = null, scope = null, destination = File(tmp.root, "Documents/Invoices").path)

    @Test
    fun theSavedRulesAreListed() = runBlocking {
        store.add(rule("b"))
        store.add(rule("A"))

        assertEquals(listOf("A", "b"), viewModel().state.value.rules?.map { it.name })
    }

    @Test
    fun previewingARuleListsWhatItWouldMoveWithoutMovingIt() = runBlocking {
        val a = file("Download/invoice-1.pdf")
        file("Download/photo.jpg")
        store.add(rule())
        val vm = viewModel()

        vm.preview(vm.state.value.rules!!.single())

        val ready = vm.state.value.preview as RunPreview.Ready
        assertEquals(listOf("invoice-1.pdf"), ready.preview.entries.map { it.name })
        assertEquals(false, ready.preview.destinationExists)
        assertTrue(a.exists())
    }

    @Test
    fun dismissingThePreviewClosesIt() = runBlocking {
        file("Download/invoice-1.pdf")
        store.add(rule())
        val vm = viewModel()
        vm.preview(vm.state.value.rules!!.single())

        vm.dismissPreview()

        assertNull(vm.state.value.preview)
    }

    @Test
    fun deletingARuleNeedsAConfirmationAndLeavesTheFiles() = runBlocking {
        val a = file("Download/invoice-1.pdf")
        store.add(rule())
        val vm = viewModel()
        val saved = vm.state.value.rules!!.single()

        vm.askDelete(saved)
        assertEquals(saved, vm.state.value.confirmDelete)
        vm.dismissDelete()
        assertEquals(1, vm.state.value.rules!!.size)

        vm.askDelete(saved)
        vm.confirmDelete()

        assertEquals(emptyList<SortRule>(), vm.state.value.rules)
        assertTrue(a.exists())
    }
}
