package com.sonson.gallery.ui.browser

import com.sonson.gallery.data.files.FileSource
import com.sonson.gallery.domain.SortKey
import com.sonson.gallery.domain.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = BrowserViewModel(FileSource(Dispatchers.Unconfined), tmp.root)

    private fun names(vm: BrowserViewModel) =
        (vm.state.value.listing as Listing.Content).entries.map { it.name }

    @Test
    fun emptyFolderShowsEmptyState() {
        assertEquals(Listing.Empty, viewModel().state.value.listing)
    }

    @Test
    fun openingAFolderThenUpReturnsToRoot() {
        val sub = File(tmp.root, "sub").apply { mkdir() }
        File(sub, "inner.txt").writeText("x")
        val vm = viewModel()

        vm.open(sub)
        assertFalse(vm.state.value.atRoot)
        assertEquals(listOf("inner.txt"), names(vm))

        assertTrue(vm.up())
        assertTrue(vm.state.value.atRoot)
        assertEquals(listOf("sub"), names(vm))
    }

    @Test
    fun upAtRootDoesNothing() {
        assertFalse(viewModel().up())
    }

    @Test
    fun changingSortReordersTheListing() {
        File(tmp.root, "a").writeText("1")
        File(tmp.root, "b").writeText("12345")
        val vm = viewModel()
        assertEquals(listOf("a", "b"), names(vm))

        vm.setSort(SortOrder(SortKey.Size, descending = true))
        assertEquals(listOf("b", "a"), names(vm))
    }

    @Test
    fun hiddenToggleRevealsDotFiles() {
        File(tmp.root, ".hidden").writeText("x")
        val vm = viewModel()
        assertEquals(Listing.Empty, vm.state.value.listing)

        vm.toggleHidden()
        assertEquals(listOf(".hidden"), names(vm))
    }
}
