package com.sonson.zettaiexplorer.ui.cleanup

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.CleanupKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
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
class CleanupViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private var savedMb = 0

    private fun viewModel(startMb: Int = 100): CleanupViewModel = CleanupViewModel(
        source = FileSource(Dispatchers.Unconfined),
        operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) })),
        volumes = FakeVolumes(tmp.root),
        exclusions = ExclusionStore(FakeExcludedFolderDao()),
        operationScope = CoroutineScope(Dispatchers.Unconfined),
        io = Dispatchers.Unconfined,
        savedLargeMb = flowOf(startMb),
        saveLargeMb = { savedMb = it },
    )

    private fun file(path: String, size: Int = 1) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeBytes(ByteArray(size)) }

    @Test
    fun theThreeListsAreScannedWhenTheirChipIsChosen() {
        file("Movies/big.bin", 2_000_000)
        file("Download/app.apk")
        file("Pictures/Screenshots/s.png")
        file("Pictures/photo.png")
        val vm = viewModel(startMb = 1)
        assertEquals(listOf("big.bin"), vm.state.value.shown.entries.map { it.name })
        vm.select(CleanupKind.Apk)
        assertEquals(listOf("app.apk"), vm.state.value.shown.entries.map { it.name })
        vm.select(CleanupKind.Screenshots)
        assertEquals(listOf("s.png"), vm.state.value.shown.entries.map { it.name })
        assertFalse(vm.state.value.shown.scanning)
    }

    @Test
    fun changingTheSizeScansAgainAndIsSaved() {
        file("a.bin", 3_000_000)
        file("b.bin", 600_000)
        val vm = viewModel(startMb = 1)
        assertEquals(listOf("a.bin"), vm.state.value.shown.entries.map { it.name })
        vm.setLargeMb(500)
        assertEquals(500, savedMb)
        assertTrue(vm.state.value.shown.entries.isEmpty())
        vm.setLargeMb(50)
        assertEquals(50, vm.state.value.largeMb)
    }

    @Test
    fun theBiggestLargeFileComesFirst() {
        file("small.bin", 1_100_000)
        file("huge.bin", 5_000_000)
        val vm = viewModel(startMb = 1)
        assertEquals(listOf("huge.bin", "small.bin"), vm.state.value.shown.entries.map { it.name })
    }

    @Test
    fun theHiddenTrashIsNeverListed() {
        file(".trash/1/old.apk")
        file("new.apk")
        val vm = viewModel()
        vm.select(CleanupKind.Apk)
        assertEquals(listOf("new.apk"), vm.state.value.shown.entries.map { it.name })
    }

    @Test
    fun pickedFilesGoToTheTrashAndLeaveTheList() {
        val keep = file("keep.apk", 10)
        val drop = file("drop.apk", 30)
        val vm = viewModel()
        vm.select(CleanupKind.Apk)
        vm.toggle(drop.path)
        assertEquals(30L, vm.state.value.freeable)
        vm.requestDelete()
        assertTrue(vm.state.value.confirm)
        vm.confirmDelete()
        assertFalse(drop.exists())
        assertTrue(keep.exists())
        assertEquals(listOf("keep.apk"), vm.state.value.shown.entries.map { it.name })
        assertTrue(vm.state.value.changed)
        assertTrue(vm.state.value.selected.isEmpty())
        assertTrue("restorable from the trash", File(tmp.root, ".trash").walkTopDown().any { it.name == "drop.apk" })
    }

    @Test
    fun theSelectionIsDroppedWhenAnotherChipIsChosen() {
        val apk = file("a.apk")
        file("Pictures/Screenshots/s.png")
        val vm = viewModel()
        vm.select(CleanupKind.Apk)
        vm.toggle(apk.path)
        vm.select(CleanupKind.Screenshots)
        assertTrue(vm.state.value.selected.isEmpty())
        vm.selectAll()
        assertEquals(1, vm.state.value.selected.size)
    }

    @Test
    fun nothingIsAskedWithNothingPicked() {
        val vm = viewModel()
        vm.requestDelete()
        assertFalse(vm.state.value.confirm)
    }
}
