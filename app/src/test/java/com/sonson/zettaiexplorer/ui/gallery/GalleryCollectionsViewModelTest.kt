package com.sonson.zettaiexplorer.ui.gallery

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
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.StorageRoot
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneOffset

/** The Gallery's collections: selecting folders, the Collections view, the dialogs and the folder picker. */
@OptIn(ExperimentalCoroutinesApi::class)
class GalleryCollectionsViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val store = CollectionStore(FakeCollectionDao())

    private class FakeIndex(val media: List<IndexedMedia>) : MediaIndex {
        override suspend fun all(): List<IndexedMedia> = media
        override suspend fun rescan(paths: List<String>) = Unit
    }

    private fun media(path: String, taken: Long, type: FileType = FileType.Image) =
        IndexedMedia(path, path.substringAfterLast('/'), type, 1L, taken)

    private fun loaded(vararg items: IndexedMedia, volumes: FakeVolumes = FakeVolumes(tmp.root)): GalleryViewModel {
        val favourites = FavouriteStore(FakeFavouriteDao())
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = favourites::moved)
        val vm = GalleryViewModel(
            FakeIndex(items.toList()), ExclusionStore(FakeExcludedFolderDao()), favourites, TagStore(FakeItemTagDao()), operations,
            store, volumes, FileSource(Dispatchers.Unconfined), SettingsStore(InMemoryPreferences()),
            CoroutineScope(Dispatchers.Unconfined), dispatcher,
            zone = { ZoneOffset.UTC }, exists = { true },
        )
        vm.refresh()
        return vm
    }

    private fun screenshots(volumes: FakeVolumes = FakeVolumes(tmp.root)) = loaded(
        media("/s/DCIM/Screenshots/a.jpg", 30),
        media("/s/DCIM/Screenshots/deep/b.jpg", 20),
        media("/s/RetroArch/screenshots/c.jpg", 10),
        media("/s/Camera/d.jpg", 40),
        volumes = volumes,
    )

    private fun paths(vm: GalleryViewModel) = vm.state.value.entries.map { it.path }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theCollectionsViewSummarisesEachCollectionWithItsCountAndNewestCover() = runTest {
        store.createOrAdd("Screens", listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots"))
        val vm = screenshots()

        vm.setView(GalleryView.Collections)

        val summary = vm.state.value.summaries.single()
        assertEquals("Screens", summary.collection.name)
        assertEquals(3, summary.itemCount)
        assertEquals("/s/DCIM/Screenshots/a.jpg", summary.cover?.path)
    }

    @Test
    fun anEmptyCollectionHasNoCoverAndAZeroCount() = runTest {
        store.createOrAdd("Empty", emptyList())
        val vm = screenshots()

        val summary = vm.state.value.summaries.single()

        assertEquals(0, summary.itemCount)
        assertNull(summary.cover)
    }

    @Test
    fun openingACollectionShowsOnlyItsMediaAndTheFiltersApplyInside() = runTest {
        val id = store.createOrAdd("Screens", listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots"))!!
        val vm = screenshots()

        vm.openCollection(id)
        assertEquals(listOf("/s/DCIM/Screenshots/a.jpg", "/s/DCIM/Screenshots/deep/b.jpg", "/s/RetroArch/screenshots/c.jpg"), paths(vm))

        vm.setFilter(GalleryFilter.Videos)
        assertTrue(paths(vm).isEmpty())
        assertEquals(id, vm.state.value.collection) // an empty result does not close it
    }

    @Test
    fun leavingTheCollectionsViewOrClosingItShowsEverythingAgain() = runTest {
        val id = store.createOrAdd("Screens", listOf("/s/RetroArch/screenshots"))!!
        val vm = screenshots()
        vm.openCollection(id)

        vm.closeCollection()
        assertEquals(4, paths(vm).size)

        vm.openCollection(id)
        vm.setView(GalleryView.Timeline)
        assertNull(vm.state.value.collection)
    }

    @Test
    fun selectedFoldersMakeANewCollectionThroughTheDialog() = runTest {
        val vm = screenshots()
        vm.setView(GalleryView.Folders)
        vm.collections.toggleFolder("/s/DCIM/Screenshots")
        vm.collections.toggleFolder("/s/RetroArch/screenshots")
        assertTrue(vm.state.value.selectingFolders)

        vm.collections.openAddDialog()
        assertEquals(GalleryDialog.AddToCollection, vm.state.value.dialog)
        vm.collections.createWithSelection("  Screenshots ")

        assertEquals(mapOf("Screenshots" to listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots")), store.collections.first().associate { it.name to it.folders })
        assertFalse(vm.state.value.selectingFolders)
        assertNull(vm.state.value.dialog)
        assertEquals(GalleryEvent.AddedToCollection("Screenshots"), vm.events.first())
    }

    @Test
    fun selectedFoldersJoinAnExistingCollection() = runTest {
        val id = store.createOrAdd("Screens", listOf("/s/Camera"))!!
        val vm = screenshots()
        vm.collections.toggleFolder("/s/DCIM/Screenshots")

        vm.collections.openAddDialog()
        vm.collections.addSelectionTo(id)

        assertEquals(listOf("/s/Camera", "/s/DCIM/Screenshots"), store.collections.first().single().folders)
        assertEquals(GalleryEvent.AddedToCollection("Screens"), vm.events.first())
    }

    @Test
    fun theAddDialogOpensOnlyWhenFoldersAreSelectedAndTheSelectionCanBeDropped() = runTest {
        val vm = screenshots()

        vm.collections.openAddDialog()
        assertNull(vm.state.value.dialog)

        vm.collections.toggleFolder("/s/Camera")
        vm.collections.openAddDialog()
        vm.collections.clearFolders()
        assertFalse(vm.state.value.selectingFolders)
        assertNull(vm.state.value.dialog)
    }

    @Test
    fun aNewEmptyCollectionIsOpenedAtOnceAndAnEmptyNameMakesNothing() = runTest {
        val vm = screenshots()

        vm.collections.createEmpty("   ")
        assertTrue(store.collections.first().isEmpty())

        vm.collections.createEmpty("Fresh")
        val id = store.collections.first().single().id
        assertEquals(GalleryView.Collections, vm.state.value.view)
        assertEquals(id, vm.state.value.collection)
        assertTrue(paths(vm).isEmpty())
    }

    @Test
    fun renamingToATakenNameIsRefusedAndAValidNameIsKept() = runTest {
        store.createOrAdd("Taken", emptyList())
        val id = store.createOrAdd("Mine", emptyList())!!
        val vm = screenshots()
        vm.collections.openManage(id)

        vm.collections.rename(id, "taken")
        assertEquals(GalleryDialog.Manage(id, renameRefused = true), vm.state.value.dialog)

        vm.collections.rename(id, "Better")
        assertEquals(GalleryDialog.Manage(id, renameRefused = false), vm.state.value.dialog)
        assertEquals(listOf("Better", "Taken"), store.collections.first().map { it.name })
    }

    @Test
    fun removingAFolderFromTheManageDialogUpdatesTheCollection() = runTest {
        val id = store.createOrAdd("Screens", listOf("/s/Camera", "/s/DCIM/Screenshots"))!!
        val vm = screenshots()

        vm.collections.removeFolder(id, "/s/Camera")

        assertEquals(listOf("/s/DCIM/Screenshots"), vm.state.value.collections.single().folders)
    }

    @Test
    fun deletingTheOpenCollectionClosesItAndLeavesTheFilesAlone() = runTest {
        val id = store.createOrAdd("Screens", listOf("/s/DCIM/Screenshots"))!!
        val vm = screenshots()
        vm.openCollection(id)

        vm.collections.requestDelete(id)
        assertEquals(GalleryDialog.ConfirmDelete(id), vm.state.value.dialog)
        vm.collections.confirmDelete(id)

        assertNull(vm.state.value.collection)
        assertNull(vm.state.value.dialog)
        assertTrue(store.collections.first().isEmpty())
        assertEquals(4, paths(vm).size)
    }

    @Test
    fun thePickerAddsTheFolderBeingShownThenTakesItOut() = runTest {
        val id = store.createOrAdd("Screens", emptyList())!!
        val vm = screenshots()
        val folder = File(tmp.root, "Pics").apply { mkdirs() }
        vm.collections.openManage(id)

        vm.collections.pickerOpen(folder)
        assertNotNull(vm.state.value.picker)
        vm.collections.pickerToggleCurrent()
        assertEquals(listOf(folder.path), store.collections.first().single().folders)

        vm.collections.pickerToggleCurrent()
        assertTrue(store.collections.first().single().folders.isEmpty())

        vm.collections.closePicker()
        assertNull(vm.state.value.picker)
    }

    @Test
    fun thePickerOnTheListOfStoragesAddsNothing() = runTest {
        val id = store.createOrAdd("Screens", emptyList())!!
        // Two storages, so that the picker does open on their list (with one it opens inside it).
        val vm = screenshots(FakeVolumes(listOf(StorageRoot(tmp.root.path, null, true), StorageRoot(File(tmp.root, "card").path, "SD", false))))
        vm.collections.openManage(id)

        vm.collections.openPicker()
        vm.collections.pickerToggleCurrent()

        assertTrue(store.collections.first().single().folders.isEmpty())
    }
}
