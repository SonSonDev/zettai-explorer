package com.sonson.zettaiexplorer.ui.settings

import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.sections.FakeSectionFolderDao
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.settings.InMemoryPreferences
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.parentInPicker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The folder picker of the settings page: storages first, then sub-folders, and the exclude / stop excluding action. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsPickerTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(volumes: FakeVolumes = FakeVolumes(tmp.root)) = SettingsViewModel(
        store = SettingsStore(InMemoryPreferences()),
        exclusions = ExclusionStore(FakeExcludedFolderDao()),
        sectionFolders = SectionFolderStore(FakeSectionFolderDao()),
        volumes = volumes,
        source = FileSource(Dispatchers.Unconfined),
        operationScope = CoroutineScope(Dispatchers.Unconfined),
        io = Dispatchers.Unconfined,
    )

    private fun folder(path: String) = File(tmp.root, path).apply { mkdirs() }

    private fun names(vm: SettingsViewModel) = vm.picker.value?.folders?.map { it.name }.orEmpty()

    @Test
    fun thePickerIsClosedUntilOpened() {
        assertNull(viewModel().picker.value)
    }

    @Test
    fun openingItListsTheMountedStorages() {
        val second = File(tmp.root, "card")
        val vm = viewModel(FakeVolumes(listOf(StorageRoot(tmp.root.path, null, true), StorageRoot(second.path, "SDCARD", false))))

        vm.openPicker()

        assertNull(vm.picker.value?.dir)
        assertEquals(listOf(tmp.root.path, second.path), vm.picker.value?.folders?.map { it.path })
    }

    @Test
    fun enteringAStorageListsItsSubFoldersSortedWithoutFilesOrHiddenOnes() {
        folder("Zebra")
        folder("alpha")
        folder(".hidden")
        File(tmp.root, "file.txt").writeText("x")
        val vm = viewModel()
        vm.openPicker()

        vm.pickerOpen(tmp.root)

        assertEquals(tmp.root, vm.picker.value?.dir)
        assertEquals(listOf("alpha", "Zebra"), names(vm))
    }

    @Test
    fun upGoesToTheParentThenBackToTheStorages() {
        folder("A/B")
        val vm = viewModel()
        vm.openPicker()
        vm.pickerOpen(File(tmp.root, "A/B"))

        vm.pickerUp()
        assertEquals(File(tmp.root, "A"), vm.picker.value?.dir)

        vm.pickerUp()
        assertEquals(tmp.root, vm.picker.value?.dir)

        // With a single storage there is no list to go back to: Up from its root stays in it.
        vm.pickerUp()
        assertEquals(tmp.root, vm.picker.value?.dir)
    }

    @Test
    fun withSeveralStoragesUpFromARootGoesBackToTheirList() {
        val second = File(tmp.root, "card").also { it.mkdirs() }
        val vm = viewModel(FakeVolumes(listOf(StorageRoot(tmp.root.path, null, true), StorageRoot(second.path, "SDCARD", false))))
        vm.openPicker()
        vm.pickerOpen(second)

        vm.pickerUp()

        assertNull(vm.picker.value?.dir)
        assertEquals(listOf(tmp.root.path, second.path), vm.picker.value?.folders?.map { it.path })
    }

    @Test
    fun openingWithASingleStorageGoesStraightInsideIt() {
        folder("DCIM")
        val vm = viewModel()

        vm.openPicker()

        assertEquals(tmp.root, vm.picker.value?.dir)
        assertEquals(listOf("DCIM"), names(vm))
    }

    @Test
    fun theActionExcludesTheFolderShownAndAgainStopsExcludingIt() {
        folder("Cache")
        val vm = viewModel()
        vm.openPicker()
        vm.pickerOpen(File(tmp.root, "Cache"))

        vm.pickerToggleCurrent()
        assertEquals(listOf(File(tmp.root, "Cache").path), vm.excluded.value)

        vm.pickerToggleCurrent()
        assertEquals(emptyList<String>(), vm.excluded.value)
    }

    @Test
    fun theActionDoesNothingOnTheListOfStorages() {
        val second = File(tmp.root, "card")
        val vm = viewModel(FakeVolumes(listOf(StorageRoot(tmp.root.path, null, true), StorageRoot(second.path, "SDCARD", false))))
        vm.openPicker()

        vm.pickerToggleCurrent()

        assertEquals(emptyList<String>(), vm.excluded.value)
    }

    @Test
    fun closingHidesThePicker() {
        val vm = viewModel()
        vm.openPicker()

        vm.closePicker()

        assertNull(vm.picker.value)
    }

    @Test
    fun theParentRuleStopsAtAStorageRoot() {
        val root = File("/storage/emulated/0")
        val card = File("/storage/1234-ABCD")
        val volumes = listOf(root, card)

        assertEquals(File("/storage/emulated/0/DCIM"), parentInPicker(File("/storage/emulated/0/DCIM/Cache"), volumes))
        assertEquals(root, parentInPicker(File("/storage/emulated/0/DCIM"), volumes))
        assertNull(parentInPicker(root, volumes))
        assertNull(parentInPicker(card, volumes))
        assertNull(parentInPicker(File("/somewhere/else"), volumes))
    }
}
