package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.ui.state.ToggleableState
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.collections.FakeCollectionDao
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.settings.InMemoryPreferences
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.IndexedMedia
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val exclusions = ExclusionStore(FakeExcludedFolderDao())
    private val favourites = FavouriteStore(FakeFavouriteDao())
    private val tags = TagStore(FakeItemTagDao())

    private class FakeIndex(var media: List<IndexedMedia>) : MediaIndex {
        var failing = false
        val rescanned = mutableListOf<String>()
        override suspend fun all(): List<IndexedMedia> = if (failing) throw SecurityException("no access") else media
        override suspend fun rescan(paths: List<String>) {
            rescanned += paths
        }
    }

    private fun media(path: String, type: FileType = FileType.Image, taken: Long = 0L) =
        IndexedMedia(path, path.substringAfterLast('/'), type, 1L, taken)

    private fun viewModel(index: MediaIndex, exists: (String) -> Boolean = { true }): GalleryViewModel {
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = favourites::moved)
        return GalleryViewModel(
            index, exclusions, favourites, tags, operations, CollectionStore(FakeCollectionDao()), FakeVolumes(tmp.root),
            FileSource(Dispatchers.Unconfined), SettingsStore(InMemoryPreferences()), CoroutineScope(Dispatchers.Unconfined), dispatcher,
            zone = { ZoneOffset.UTC }, exists = exists,
        )
    }

    private fun paths(vm: GalleryViewModel) = vm.state.value.entries.map { it.path }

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

        assertEquals(listOf("/s/b.jpg", "/s/a.jpg"), paths(vm))
    }

    @Test
    fun theFilterNarrowsTheListWithoutReadingTheIndexAgain() = runTest {
        val index = FakeIndex(listOf(media("/s/a.jpg"), media("/s/b.mp4", FileType.Video)))
        val vm = viewModel(index)
        vm.refresh()
        index.media = emptyList()

        vm.setFilter(GalleryFilter.Videos)

        assertEquals(listOf("/s/b.mp4"), paths(vm))
    }

    @Test
    fun anExclusionCutsTheListAtOnceAndRemovingItBringsTheMediaBack() = runTest {
        val vm = viewModel(FakeIndex(listOf(media("/s/Cache/a.jpg"), media("/s/b.jpg"))))
        vm.refresh()

        exclusions.add("/s/Cache")
        assertEquals(listOf("/s/b.jpg"), paths(vm))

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

        assertEquals(listOf("/s/new.jpg", "/s/a.jpg"), paths(vm))
        assertFalse(vm.state.value.loading)
    }

    // Selection, stars and tags -----------------------------------------------------------------------------------------

    private fun loaded(vararg items: IndexedMedia, exists: (String) -> Boolean = { true }): Pair<GalleryViewModel, FakeIndex> {
        val index = FakeIndex(items.toList())
        return viewModel(index, exists).also { it.refresh() } to index
    }

    @Test
    fun aTapOnSelectionTogglesAndSelectAllTakesWhatIsShown() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"), media("/s/b.jpg"))

        vm.toggleSelection("/s/a.jpg")
        assertTrue(vm.state.value.selecting)
        vm.toggleSelection("/s/a.jpg")
        assertFalse(vm.state.value.selecting)

        vm.selectAll()
        assertEquals(setOf("/s/a.jpg", "/s/b.jpg"), vm.state.value.selection)
        vm.clearSelection()
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test
    fun theStarButtonStarsTheSelectionThenRemovesTheStarsAndLeavesSelectionMode() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"), media("/s/b.jpg"))
        vm.toggleSelection("/s/a.jpg")

        vm.toggleFavourite()

        assertEquals(setOf("/s/a.jpg"), vm.state.value.favourites)
        assertFalse(vm.state.value.selecting)

        vm.toggleSelection("/s/a.jpg")
        assertTrue(vm.state.value.selectionStarred)
        vm.toggleFavourite()
        assertTrue(vm.state.value.favourites.isEmpty())
    }

    @Test
    fun favouritesOnlyShowsTheStarsAndFollowsThemLive() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg", taken = 2), media("/s/b.jpg", taken = 1))
        vm.toggleFavouritesOnly()
        assertTrue(paths(vm).isEmpty())

        favourites.add(listOf("/s/b.jpg"))

        assertEquals(listOf("/s/b.jpg"), paths(vm))
        vm.toggleFavouritesOnly()
        assertEquals(2, paths(vm).size)
    }

    @Test
    fun aTagIsAddedToTheWholeSelectionAndRemovedWhenEveryoneHasIt() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"), media("/s/b.jpg"))
        vm.toggleSelection("/s/a.jpg")
        vm.toggleSelection("/s/b.jpg")

        vm.toggleTag("voyage")
        assertEquals(ToggleableState.On, vm.state.value.tagCheck("voyage"))
        assertEquals(listOf("voyage"), vm.state.value.tags["/s/b.jpg"])

        vm.toggleTag("voyage")
        assertEquals(ToggleableState.Off, vm.state.value.tagCheck("voyage"))
    }

    @Test
    fun aTagCheckIsADashWhenOnlySomeCarryIt() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"), media("/s/b.jpg"))
        tags.add(listOf("/s/a.jpg"), "plage")
        vm.toggleSelection("/s/a.jpg")
        vm.toggleSelection("/s/b.jpg")

        assertEquals(ToggleableState.Indeterminate, vm.state.value.tagCheck("plage"))
    }

    @Test
    fun theTagFilterKeepsTheTaggedItemsAndAnotherTapClearsIt() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg", taken = 2), media("/s/b.jpg", taken = 1))
        tags.add(listOf("/s/b.jpg"), "Été")

        vm.toggleTagFilter("ete")
        assertEquals(listOf("/s/b.jpg"), paths(vm))

        vm.toggleTagFilter("Été")
        assertEquals(2, paths(vm).size)
    }

    @Test
    fun anItemThatLeavesTheListIsNoLongerSelected() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"), media("/s/b.mp4", FileType.Video))
        vm.toggleSelection("/s/b.mp4")

        vm.setFilter(GalleryFilter.Photos)

        assertTrue(vm.state.value.selection.isEmpty())
    }

    // Delete ------------------------------------------------------------------------------------------------------------

    private fun realFile(name: String) = File(tmp.root, name).apply { writeText("x") }

    @Test
    fun deletingAsksFirstThenGoesToTheTrashTellsTheIndexAndLeavesTheGallery() = runTest {
        val a = realFile("a.jpg")
        val b = realFile("b.jpg")
        val index = FakeIndex(listOf(media(a.path, taken = 2), media(b.path, taken = 1)))
        val vm = viewModel(index, exists = { File(it).exists() })
        vm.refresh()
        vm.toggleSelection(a.path)

        vm.requestDelete()
        assertTrue(vm.state.value.confirmDelete)
        assertTrue(a.exists())

        vm.deleteSelection()

        assertFalse(a.exists())
        assertEquals(listOf(b.path), paths(vm))
        assertEquals(listOf(a.path), index.rescanned)
        assertTrue(vm.state.value.selection.isEmpty())
        assertFalse(vm.state.value.confirmDelete)
    }

    @Test
    fun refusingTheConfirmationKeepsTheFileAndTheSelection() = runTest {
        val a = realFile("a.jpg")
        val index = FakeIndex(listOf(media(a.path)))
        val vm = viewModel(index, exists = { File(it).exists() })
        vm.refresh()
        vm.toggleSelection(a.path)
        vm.requestDelete()

        vm.dismissDelete()

        assertTrue(a.exists())
        assertFalse(vm.state.value.confirmDelete)
        assertEquals(setOf(a.path), vm.state.value.selection)
    }

    @Test
    fun askingToDeleteWithNothingSelectedAsksNothing() = runTest {
        val vm = viewModel(FakeIndex(listOf(media("/s/a.jpg"))))
        vm.refresh()

        vm.requestDelete()

        assertFalse(vm.state.value.confirmDelete)
    }

    // Folders -----------------------------------------------------------------------------------------------------------

    private fun twoFolders() = loaded(
        media("/s/DCIM/a.jpg", taken = 3),
        media("/s/DCIM/b.jpg", taken = 2),
        media("/s/DCIM/Sub/c.jpg", taken = 1),
        media("/s/Pics/d.mp4", FileType.Video, taken = 5),
    ).first

    @Test
    fun theFoldersViewListsTheFoldersNewestFirst() = runTest {
        val vm = twoFolders()

        vm.setView(GalleryView.Folders)

        assertEquals(GalleryView.Folders, vm.state.value.view)
        assertEquals(listOf("/s/Pics", "/s/DCIM", "/s/DCIM/Sub"), vm.state.value.folders.map { it.path })
        assertEquals(listOf(1, 2, 1), vm.state.value.folders.map { it.count })
    }

    @Test
    fun openingAFolderShowsOnlyItsOwnMediaAndClosingItShowsAllAgain() = runTest {
        val vm = twoFolders()

        vm.openFolder("/s/DCIM")
        assertEquals(listOf("/s/DCIM/a.jpg", "/s/DCIM/b.jpg"), paths(vm))
        assertEquals(4, vm.state.value.folders.sumOf { it.count })

        vm.closeFolder()
        assertEquals(4, paths(vm).size)
    }

    @Test
    fun theFilterAppliesInsideAFolderAndToTheFoldersList() = runTest {
        val vm = twoFolders()

        vm.setFilter(GalleryFilter.Videos)

        assertEquals(listOf("/s/Pics"), vm.state.value.folders.map { it.path })
    }

    @Test
    fun aFolderThatNothingFillsAnymoreIsClosed() = runTest {
        val vm = twoFolders()
        vm.openFolder("/s/Pics")
        assertEquals(listOf("/s/Pics/d.mp4"), paths(vm))

        vm.setFilter(GalleryFilter.Photos)

        assertEquals(null, vm.state.value.folder)
        assertEquals(3, paths(vm).size)
    }

    @Test
    fun switchingViewLeavesTheOpenFolderAndTheSelection() = runTest {
        val vm = twoFolders()
        vm.openFolder("/s/DCIM")
        vm.toggleSelection("/s/DCIM/a.jpg")

        vm.setView(GalleryView.Timeline)

        assertEquals(null, vm.state.value.folder)
        assertTrue(vm.state.value.selection.isEmpty())
    }

    // Layout ------------------------------------------------------------------------------------------------------------

    @Test
    fun theLayoutAndTheDensityStartAtTheGridAndNormalAndFollowTheSettings() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg"))
        assertEquals(GalleryLayout.Grid, vm.state.value.layout)
        assertEquals(GalleryDensity.Normal, vm.state.value.density)

        vm.setLayout(GalleryLayout.Masonry)
        vm.setDensity(GalleryDensity.Dense)

        assertEquals(GalleryLayout.Masonry, vm.state.value.layout)
        assertEquals(GalleryDensity.Dense, vm.state.value.density)
    }

    @Test
    fun changingTheLayoutKeepsTheListTheFiltersAndTheSelection() = runTest {
        val (vm, _) = loaded(media("/s/a.jpg", taken = 2), media("/s/b.jpg", taken = 1))
        vm.toggleSelection("/s/a.jpg")

        vm.setLayout(GalleryLayout.Mosaic)

        assertEquals(listOf("/s/a.jpg", "/s/b.jpg"), paths(vm))
        assertEquals(setOf("/s/a.jpg"), vm.state.value.selection)
    }
}
