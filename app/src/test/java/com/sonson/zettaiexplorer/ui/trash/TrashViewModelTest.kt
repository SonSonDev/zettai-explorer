package com.sonson.zettaiexplorer.ui.trash

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.TrashStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrashViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var operations: FileOperations
    private lateinit var vm: TrashViewModel

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        operations = FileOperations(Dispatchers.Unconfined, TrashStore(File(root, ".trash")))
        vm = TrashViewModel(operations, CoroutineScope(Dispatchers.Unconfined))
    }

    private fun file(path: String, text: String = "x") =
        File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private suspend fun trash(vararg files: File) = operations.delete(files.map { it.path })

    private fun ids() = vm.state.value.entries!!.map { it.id }

    @Test
    fun refreshListsTheTrash() = runTest {
        trash(file("a.txt"), file("b.txt"))
        vm.refresh()
        assertEquals(2, vm.state.value.entries!!.size)
    }

    @Test
    fun selectionToggleSelectAllAndBack() = runTest {
        trash(file("a.txt"), file("b.txt"))
        vm.refresh()

        vm.toggleSelection(ids()[0])
        assertTrue(vm.state.value.selecting)
        vm.selectAll()
        assertEquals(2, vm.state.value.selection.size)
        assertTrue(vm.up())
        assertFalse(vm.state.value.selecting)
        assertFalse(vm.up())
    }

    @Test
    fun restoreBringsTheSelectedItemsBack() = runTest {
        val a = file("a.txt", "A")
        file("b.txt", "B")
        trash(a)
        vm.refresh()
        vm.toggleSelection(ids()[0])

        vm.restoreSelected()
        val event = vm.events.first() as TrashEvent.Restored

        assertEquals(1, event.restored)
        assertEquals("A", a.readText())
        assertTrue(vm.state.value.entries!!.isEmpty())
    }

    @Test
    fun deletingForeverNeedsConfirmation() = runTest {
        trash(file("a.txt"))
        vm.refresh()
        vm.toggleSelection(ids()[0])

        vm.requestDeleteSelected()
        assertEquals(TrashConfirm.DeleteSelected, vm.state.value.confirm)
        assertEquals(1, vm.state.value.entries!!.size) // nothing deleted yet

        vm.confirm()
        assertEquals(1, (vm.events.first() as TrashEvent.DeletedForever).count)
        assertTrue(vm.state.value.entries!!.isEmpty())
    }

    @Test
    fun dismissingTheConfirmationDeletesNothing() = runTest {
        trash(file("a.txt"))
        vm.refresh()
        vm.toggleSelection(ids()[0])
        vm.requestDeleteSelected()

        vm.dismissConfirm()

        assertNull(vm.state.value.confirm)
        assertEquals(1, vm.state.value.entries!!.size)
        assertTrue(vm.state.value.selecting)
    }

    @Test
    fun emptyingTheTrashNeedsConfirmationAndRemovesEverything() = runTest {
        trash(file("a.txt"), file("b.txt"))
        vm.refresh()

        vm.requestEmpty()
        assertEquals(TrashConfirm.EmptyAll, vm.state.value.confirm)
        vm.confirm()

        assertEquals(2, (vm.events.first() as TrashEvent.DeletedForever).count)
        assertTrue(vm.state.value.entries!!.isEmpty())
    }

    @Test
    fun emptyingAnEmptyTrashAsksNothing() = runTest {
        vm.refresh()
        vm.requestEmpty()
        assertNull(vm.state.value.confirm)
    }
}
