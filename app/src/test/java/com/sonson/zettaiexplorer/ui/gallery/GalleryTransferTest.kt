package com.sonson.zettaiexplorer.ui.gallery

import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.collections.FakeCollectionDao
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.ClipboardMode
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
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.NameProblem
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneOffset

/** "Move to" and "Copy to" in the Gallery: the picker, then the hand-over of the selection to the explorer's paste. */
@OptIn(ExperimentalCoroutinesApi::class)
class GalleryTransferTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeIndex(val media: List<IndexedMedia>) : MediaIndex {
        override suspend fun all(): List<IndexedMedia> = media
        override suspend fun rescan(paths: List<String>) = Unit
    }

    private lateinit var source: File
    private lateinit var destination: File
    private lateinit var a: String
    private lateinit var b: String

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        source = tmp.newFolder("storage", "Pictures")
        destination = tmp.newFolder("storage", "Sorted")
        a = File(source, "a.jpg").path
        b = File(source, "b.jpg").path
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun gallery(volumes: FakeVolumes = FakeVolumes(tmp.root)): GalleryViewModel {
        val favourites = FavouriteStore(FakeFavouriteDao())
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = favourites::moved)
        val items = listOf(a, b).mapIndexed { i, path -> IndexedMedia(path, File(path).name, FileType.Image, 1L, 10L - i) }
        return GalleryViewModel(
            FakeIndex(items), ExclusionStore(FakeExcludedFolderDao()), favourites, TagStore(FakeItemTagDao()), operations,
            CollectionStore(FakeCollectionDao()), volumes, FileSource(Dispatchers.Unconfined),
            SettingsStore(InMemoryPreferences()), CoroutineScope(Dispatchers.Unconfined), dispatcher,
            zone = { ZoneOffset.UTC }, exists = { true },
        ).also { it.refresh() }
    }

    @Test
    fun movingOpensThePickerAndTheChosenFolderReceivesTheSelection() = runTest {
        val vm = gallery()
        vm.toggleSelection(a)
        vm.toggleSelection(b)

        vm.requestTransfer(ClipboardMode.Cut)
        assertEquals(ClipboardMode.Cut, vm.state.value.transfer)
        assertNotNull(vm.state.value.picker)

        vm.collections.pickerOpen(destination)
        vm.confirmTransfer()

        assertEquals(GalleryEvent.Transfer(listOf(a, b), destination, ClipboardMode.Cut), vm.events.first())
        assertNull(vm.state.value.picker)
        assertNull(vm.state.value.transfer)
        assertEquals(emptySet<String>(), vm.state.value.selection)
    }

    @Test
    fun copyingKeepsTheModeAndNothingHappensWithoutAFolder() = runTest {
        val vm = gallery(FakeVolumes(listOf(StorageRoot(tmp.root.path, null, true), StorageRoot(File(tmp.root, "card").path, "SD", false))))
        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Copy)

        // The list of storages is showing: no folder is chosen yet, so nothing is handed over and the picker stays.
        vm.confirmTransfer()
        assertEquals(ClipboardMode.Copy, vm.state.value.transfer)
        assertNotNull(vm.state.value.picker)

        vm.collections.pickerOpen(destination)
        vm.confirmTransfer()
        assertEquals(GalleryEvent.Transfer(listOf(a), destination, ClipboardMode.Copy), vm.events.first())
    }

    @Test
    fun movingIntoTheFolderTheItemsAreAlreadyInDoesNothingButACopyMakesADuplicate() = runTest {
        val vm = gallery()
        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Cut)
        vm.collections.pickerOpen(source)
        vm.confirmTransfer()
        assertEquals(GalleryEvent.AlreadyThere, vm.events.first())

        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Copy)
        vm.collections.pickerOpen(source)
        vm.confirmTransfer()
        assertEquals(GalleryEvent.Transfer(listOf(a), source, ClipboardMode.Copy), vm.events.first())
    }

    @Test
    fun cancellingClosesThePickerAndForgetsTheMode() = runTest {
        val vm = gallery()
        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Cut)

        vm.cancelTransfer()

        assertNull(vm.state.value.picker)
        assertNull(vm.state.value.transfer)
        assertEquals(setOf(a), vm.state.value.selection) // the selection is kept: the user may choose again
    }

    @Test
    fun aFolderMadeInThePickerIsEnteredAndARefusedNameIsExplained() = runTest {
        val vm = gallery()
        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Cut)
        vm.collections.pickerOpen(destination)

        vm.collections.pickerCreateFolder("Trip")
        assertEquals(File(destination, "Trip"), vm.state.value.picker?.dir)
        assertTrue(File(destination, "Trip").isDirectory)

        vm.collections.pickerOpen(destination)
        vm.collections.pickerCreateFolder("Trip")
        assertEquals(NameProblem.Taken, vm.state.value.picker?.createProblem)
        assertEquals(destination, vm.state.value.picker?.dir) // nothing changed

        vm.collections.pickerCreateEdited()
        assertNull(vm.state.value.picker?.createProblem)
    }

    @Test
    fun theDestinationOfATransferBecomesTheNewestShortcut() = runTest {
        val vm = gallery()
        vm.toggleSelection(a)
        vm.requestTransfer(ClipboardMode.Copy)
        vm.collections.pickerOpen(destination)
        vm.confirmTransfer()

        assertEquals(listOf(destination.path), vm.state.value.recentDestinations)
    }

    @Test
    fun withNothingSelectedThereIsNothingToTransfer() = runTest {
        val vm = gallery()

        vm.requestTransfer(ClipboardMode.Cut)

        assertNull(vm.state.value.transfer)
        assertNull(vm.state.value.picker)
    }
}
