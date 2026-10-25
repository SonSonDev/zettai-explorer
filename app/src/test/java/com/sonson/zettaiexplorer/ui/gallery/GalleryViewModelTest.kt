package com.sonson.zettaiexplorer.ui.gallery

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.IndexedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val exclusions = ExclusionStore(FakeExcludedFolderDao())

    private class FakeIndex(var media: List<IndexedMedia>) : MediaIndex {
        var failing = false
        override suspend fun all(): List<IndexedMedia> = if (failing) throw SecurityException("no access") else media
    }

    private fun media(path: String, type: FileType = FileType.Image, taken: Long = 0L) =
        IndexedMedia(path, path.substringAfterLast('/'), type, 1L, taken)

    private fun viewModel(index: MediaIndex, exists: (String) -> Boolean = { true }) =
        GalleryViewModel(index, exclusions, dispatcher, zone = { ZoneOffset.UTC }, exists = exists)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theListIsLoadingUntilTheFirstReadEnds() = runTest {
        val vm = viewModel(FakeIndex(emptyList()))

        assertTrue(vm.state.value.loading)
        vm.refresh()

        assertFalse(vm.state.value.loading)
        assertTrue(vm.state.value.groups.isEmpty())
    }

    @Test
    fun refreshListsTheMediaNewestFirstAndDropsWhatIsGone() = runTest {
        val index = FakeIndex(listOf(media("/s/a.jpg", taken = 10), media("/s/b.jpg", taken = 20), media("/s/gone.jpg", taken = 30)))
        val vm = viewModel(index, exists = { it != "/s/gone.jpg" })

        vm.refresh()

        assertEquals(listOf("/s/b.jpg", "/s/a.jpg"), vm.state.value.entries.map { it.path })
    }

    @Test
    fun theFilterNarrowsTheListWithoutReadingTheIndexAgain() = runTest {
        val index = FakeIndex(listOf(media("/s/a.jpg"), media("/s/b.mp4", FileType.Video)))
        val vm = viewModel(index)
        vm.refresh()
        index.media = emptyList()

        vm.setFilter(GalleryFilter.Videos)

        assertEquals(listOf("/s/b.mp4"), vm.state.value.entries.map { it.path })
    }

    @Test
    fun anExclusionCutsTheListAtOnceAndRemovingItBringsTheMediaBack() = runTest {
        val vm = viewModel(FakeIndex(listOf(media("/s/Cache/a.jpg"), media("/s/b.jpg"))))
        vm.refresh()

        exclusions.add("/s/Cache")
        assertEquals(listOf("/s/b.jpg"), vm.state.value.entries.map { it.path })

        exclusions.remove("/s/Cache")
        assertEquals(2, vm.state.value.entries.size)
    }

    @Test
    fun aRefusedReadShowsAnErrorAndAnEmptyList() = runTest {
        val index = FakeIndex(listOf(media("/s/a.jpg")))
        val vm = viewModel(index)
        index.failing = true

        vm.refresh()

        assertTrue(vm.state.value.failed)
        assertTrue(vm.state.value.entries.isEmpty())
    }

    @Test
    fun aLaterReadKeepsTheListOnScreenAndPicksUpNewMedia() = runTest {
        val index = FakeIndex(listOf(media("/s/a.jpg", taken = 1)))
        val vm = viewModel(index)
        vm.refresh()
        index.media = index.media + media("/s/new.jpg", taken = 5)

        vm.refresh()

        assertEquals(listOf("/s/new.jpg", "/s/a.jpg"), vm.state.value.entries.map { it.path })
        assertFalse(vm.state.value.loading)
    }
}
