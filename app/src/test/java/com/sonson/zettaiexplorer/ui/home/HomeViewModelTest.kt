package com.sonson.zettaiexplorer.ui.home

import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.home.HomeCountSource
import com.sonson.zettaiexplorer.domain.HomeCounts
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        volumes: FakeVolumes = FakeVolumes(tmp.root),
        counter: (suspend () -> HomeCounts)? = null,
        layout: HomeLayout = HomeLayout.Default,
    ) = HomeViewModel(volumes, counter?.let { count -> HomeCountSource { count() } }, flowOf(layout), Dispatchers.Unconfined, tmp.root)

    @Test
    fun theCountsAreMadeAtStartAndEachTimeThePageIsRefreshed() {
        var calls = 0
        val vm = viewModel(counter = { calls++; HomeCounts(mapOf(HomeEntry.Images to calls)) })
        assertEquals(1, vm.state.value.counts[HomeEntry.Images])

        vm.refresh()

        assertEquals(2, vm.state.value.counts[HomeEntry.Images])
    }

    @Test
    fun theLayoutOfTheSettingsReachesTheState() {
        val layout = HomeLayout.Default.shown(HomeEntry.Pdf, false)
        assertEquals(layout, viewModel(layout = layout).state.value.layout)
    }

    @Test
    fun theMountedVolumesAreListedAndTheInternalStorageIsTheFallback() {
        val vm = viewModel()
        assertEquals(listOf(tmp.root.path), vm.state.value.roots.map { it.path })

        val card = File(tmp.root, "card")
        val volumes = FakeVolumes(tmp.root)
        volumes.roots = volumes.roots + com.sonson.zettaiexplorer.domain.StorageRoot(card.path, "Card", primary = false)
        assertEquals(2, viewModel(volumes).state.value.roots.size)

        volumes.roots = emptyList()
        assertEquals(listOf(tmp.root.path), viewModel(volumes).state.value.roots.map { it.path })
    }
}
