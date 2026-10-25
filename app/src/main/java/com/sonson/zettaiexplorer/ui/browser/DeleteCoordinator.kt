package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.TrashedItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The delete flow, split from the ViewModel: the selection goes to the trash, with an undo (see [FileOperations.delete]). */
internal class DeleteCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val reload: () -> Unit,
) {
    /** Folders are confirmed first (they may hold many files); plain files go straight to the trash with an undo. */
    fun request() {
        val current = state.value
        if (current.selection.isEmpty()) return
        if (current.selection.any { File(it).isDirectory }) {
            state.update { it.copy(confirmDelete = true) }
        } else {
            deleteSelection()
        }
    }

    fun dismiss() = state.update { it.copy(confirmDelete = false) }

    fun deleteSelection() {
        val paths = state.value.selection.toList()
        if (paths.isEmpty()) return
        state.update { it.copy(confirmDelete = false, selection = emptySet()) }
        operationScope.launch {
            val items = operations.delete(paths)
            events.send(if (items.isEmpty()) BrowserEvent.DeleteFailed(paths.size) else BrowserEvent.Deleted(paths.size, items))
            reload()
        }
    }

    fun undo(items: List<TrashedItem>) {
        operationScope.launch {
            operations.restore(items)
            reload()
        }
    }
}
