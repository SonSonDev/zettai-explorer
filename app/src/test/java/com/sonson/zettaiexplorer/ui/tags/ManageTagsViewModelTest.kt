package com.sonson.zettaiexplorer.ui.tags

import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ManageTagsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val store = TagStore(FakeItemTagDao())
    private lateinit var viewModel: ManageTagsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = ManageTagsViewModel(store, dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun kotlinx.coroutines.test.TestScope.ready(block: suspend () -> Unit) {
        store.add(listOf("/s/a", "/s/b"), "artist:Aoi")
        store.add(listOf("/s/a"), "artist:Ann-Lee")
        store.add(listOf("/s/c"), "color")
        val job = viewModel.state.onEach { }.launchIn(backgroundScope)
        advanceUntilIdle()
        block()
        job.cancel()
    }

    private fun names() = viewModel.state.value.groups.flatMap { it.tags }

    @Test
    fun theTagsAreListedByNamespaceWithTheirUseCount() = runTest(dispatcher) {
        ready {
            assertEquals(listOf("artist:Aoi", "artist:Ann-Lee", "color"), names())
            assertEquals(2, viewModel.state.value.usage["artist:Aoi"])
        }
    }

    @Test
    fun renamingChangesTheTagEverywhere() = runTest(dispatcher) {
        ready {
            viewModel.askRename("color")
            viewModel.setText("colour")
            viewModel.confirm()
            advanceUntilIdle()

            assertTrue("colour" in names())
            assertTrue("color" !in names())
            assertNull(viewModel.state.value.dialog)
        }
    }

    @Test
    fun renamingToATagInUseIsAnnouncedAsAMerge() = runTest(dispatcher) {
        ready {
            viewModel.askRename("artist:Ann-Lee")
            viewModel.setText("artist:aoi")
            advanceUntilIdle()

            val dialog = viewModel.state.value.dialog as ManageDialog.Rename
            assertTrue(dialog.change?.merges == true)
            viewModel.confirm()
            advanceUntilIdle()
            assertEquals(listOf("artist:Aoi", "color"), names())
            assertEquals(3 - 0, store.tagsByPath.first().size)
        }
    }

    @Test
    fun anUnchangedNameConfirmsNothing() = runTest(dispatcher) {
        ready {
            viewModel.askRename("color")
            advanceUntilIdle()
            assertNull((viewModel.state.value.dialog as ManageDialog.Rename).change)
            viewModel.setText("color")
            advanceUntilIdle()
            assertNull((viewModel.state.value.dialog as ManageDialog.Rename).change)
        }
    }

    @Test
    fun deletingRemovesTheTagFromEveryItemAfterTheQuestion() = runTest(dispatcher) {
        ready {
            viewModel.askDelete("artist:Aoi")
            advanceUntilIdle()
            assertEquals(2, (viewModel.state.value.dialog as ManageDialog.Delete).items)
            assertTrue("artist:Aoi" in names())

            viewModel.confirm()
            advanceUntilIdle()

            assertTrue("artist:Aoi" !in names())
        }
    }

    @Test
    fun dismissingTheQuestionChangesNothing() = runTest(dispatcher) {
        ready {
            viewModel.askDelete("color")
            viewModel.dismiss()
            advanceUntilIdle()

            assertEquals(3, names().size)
        }
    }

    @Test
    fun mergingTakesTheMostUsedTagAsTheDefaultSurvivor() = runTest(dispatcher) {
        ready {
            viewModel.toggle("artist:Aoi")
            viewModel.toggle("artist:Ann-Lee")
            advanceUntilIdle()
            viewModel.askMerge()
            advanceUntilIdle()
            assertEquals("artist:Aoi", (viewModel.state.value.dialog as ManageDialog.Merge).target)

            viewModel.confirm()
            advanceUntilIdle()

            assertEquals(listOf("artist:Aoi", "color"), names())
            assertTrue(viewModel.state.value.selection.isEmpty())
        }
    }

    @Test
    fun mergingNeedsAtLeastTwoTags() = runTest(dispatcher) {
        ready {
            viewModel.toggle("color")
            advanceUntilIdle()
            viewModel.askMerge()

            assertNull(viewModel.state.value.dialog)
        }
    }

    @Test
    fun renamingAGroupRenamesAllItsTags() = runTest(dispatcher) {
        ready {
            viewModel.askRenameNamespace("artist")
            viewModel.setText("author")
            viewModel.confirm()
            advanceUntilIdle()

            assertEquals(listOf("author:Aoi", "author:Ann-Lee", "color"), names())
        }
    }

    @Test
    fun theFilterNarrowsTheListIgnoringCaseAndAccents() = runTest(dispatcher) {
        ready {
            viewModel.setQuery("ANN")
            advanceUntilIdle()

            assertEquals(listOf("artist:Ann-Lee"), names())
            assertEquals(3, viewModel.state.value.total)
        }
    }
}
