package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The delete flow, split from the ViewModel: the selection is confirmed, then goes to the trash (see [FileOperations.delete]). */
internal class DeleteCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val reload: () -> Unit,
) {
    /** Asks first, whatever is selected: nothing leaves the folder until the dialog is confirmed. */
    fun request() {
        if (state.value.selection.isEmpty()) return
        state.update { it.copy(confirmDelete = true) }
    }

    fun dismiss() = state.update { it.copy(confirmDelete = false) }

    fun deleteSelection() {
        val paths = state.value.selection.toList()
        if (paths.isEmpty()) return
        state.update { it.copy(confirmDelete = false, selection = emptySet()) }
        operationScope.launch {
            val items = operations.delete(paths)
            if (items.isEmpty()) events.send(BrowserEvent.DeleteFailed(paths.size))
            reload()
        }
    }
}
