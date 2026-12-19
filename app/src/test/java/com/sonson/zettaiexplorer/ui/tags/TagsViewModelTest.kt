package com.sonson.zettaiexplorer.ui.tags

import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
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
class TagsViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val store = TagStore(FakeItemTagDao())
    private lateinit var viewModel: TagsViewModel
    private lateinit var a: String
    private lateinit var b: String

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = TagsViewModel(store, dispatcher)
        a = tmp.newFile("a.cbz").path
        b = tmp.newFile("b.cbz").path
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.ready(block: suspend () -> Unit) {
        store.add(listOf(a, b), "artist:Aoi")
        store.add(listOf(a), "color")
        val job = viewModel.state.onEach { }.launchIn(backgroundScope)
        advanceUntilIdle()
        block()
        job.cancel()
    }

    private val picked get() = viewModel.state.value.picked
    private val paths get() = viewModel.state.value.paths

    @Test
    fun nothingPickedListsNoFile() = runTest(dispatcher) {
        ready {
            assertTrue(viewModel.state.value.loaded)
            assertTrue(paths.isEmpty())
            assertEquals(2, viewModel.state.value.counts["artist:Aoi"])
        }
    }

    @Test
    fun pickingNarrowsTheFilesAndTakingTheTagOffWidensThemAgain() = runTest(dispatcher) {
        ready {
            viewModel.toggle("artist:Aoi")
            advanceUntilIdle()
            assertEquals(setOf(a, b), paths.toSet())
            viewModel.toggle("color")
            advanceUntilIdle()
            assertEquals(listOf(a), paths)
            viewModel.toggle("color")
            advanceUntilIdle()
            assertEquals(setOf(a, b), paths.toSet())
        }
    }

    @Test
    fun clearDropsEveryPick() = runTest(dispatcher) {
        ready {
            viewModel.toggle("artist:Aoi")
            viewModel.toggle("color")
            advanceUntilIdle()
            viewModel.clear()
            advanceUntilIdle()
            assertTrue(picked.isEmpty())
            assertTrue(paths.isEmpty())
        }
    }

    @Test
    fun aPickedTagThatIsDeletedLeavesThePicks() = runTest(dispatcher) {
        ready {
            viewModel.toggle("color")
            advanceUntilIdle()
            assertEquals(setOf("color"), picked)
            store.deleteEverywhere("color")
            advanceUntilIdle()
            assertFalse("color" in picked)
        }
    }

    @Test
    fun aFileDeletedSinceIsNotListed() = runTest(dispatcher) {
        ready {
            viewModel.toggle("artist:Aoi")
            advanceUntilIdle()
            File(b).delete()
            // The list is recomputed on the next change of the picks or of the tags.
            viewModel.toggle("color")
            advanceUntilIdle()
            viewModel.toggle("color")
            advanceUntilIdle()
            assertEquals(listOf(a), paths)
        }
    }
}
