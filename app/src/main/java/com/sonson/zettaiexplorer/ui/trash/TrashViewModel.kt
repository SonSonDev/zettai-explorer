package com.sonson.zettaiexplorer.ui.trash

import androidx.lifecycle.ViewModel
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.TrashEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the user must confirm before something is deleted for good. */
enum class TrashConfirm { DeleteSelected, EmptyAll }

data class TrashState(
    /** Null while loading. */
    val entries: List<TrashEntry>? = null,
    val selection: Set<String> = emptySet(),
    val confirm: TrashConfirm? = null,
) {
    val selecting: Boolean get() = selection.isNotEmpty()
}

sealed interface TrashEvent {
    data class Restored(val restored: Int, val failed: Int) : TrashEvent
    data class DeletedForever(val count: Int) : TrashEvent
}

/** Trash screen state. Like the explorer, operations run on the application scope so they outlive the screen. */
class TrashViewModel(
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow(TrashState())
    val state: StateFlow<TrashState> = _state.asStateFlow()

    private val _events = Channel<TrashEvent>(Channel.BUFFERED)
    val events: Flow<TrashEvent> = _events.receiveAsFlow()

    /** Reloads the list; called each time the screen opens, since the trash changes elsewhere. */
    fun refresh() {
        operationScope.launch {
            val entries = operations.listTrash()
            _state.update { state ->
                val ids = entries.mapTo(HashSet()) { it.id }
                state.copy(entries = entries, selection = state.selection.filterTo(LinkedHashSet()) { it in ids })
            }
        }
    }

    /** Back: leaves selection mode first. False when there is nothing to leave (the screen then closes). */
    fun up(): Boolean {
        if (!_state.value.selecting) return false
        clearSelection()
        return true
    }

    fun toggleSelection(id: String) = _state.update {
        it.copy(selection = if (id in it.selection) it.selection - id else it.selection + id)
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun selectAll() = _state.update { state ->
        state.copy(selection = state.entries.orEmpty().mapTo(LinkedHashSet()) { it.id })
    }

    fun restoreSelected() {
        val state = _state.value
        val items = state.entries.orEmpty().filter { it.id in state.selection }.map { it.toItem() }
        if (items.isEmpty()) return
        _state.update { it.copy(selection = emptySet()) }
        operationScope.launch {
            val restored = operations.restore(items)
            _events.send(TrashEvent.Restored(restored.size, items.size - restored.size))
            refresh()
        }
    }

    fun requestDeleteSelected() {
        if (_state.value.selecting) _state.update { it.copy(confirm = TrashConfirm.DeleteSelected) }
    }

    fun requestEmpty() {
        if (!_state.value.entries.isNullOrEmpty()) _state.update { it.copy(confirm = TrashConfirm.EmptyAll) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    /** Carries out what [TrashState.confirm] announced: the only irreversible operation of the app. */
    fun confirm() {
        val state = _state.value
        val action = state.confirm ?: return
        _state.update { it.copy(confirm = null, selection = emptySet()) }
        operationScope.launch {
            val count = when (action) {
                TrashConfirm.DeleteSelected -> operations.deleteForever(state.selection)
                TrashConfirm.EmptyAll -> operations.emptyTrash()
            }
            _events.send(TrashEvent.DeletedForever(count))
            refresh()
        }
    }
}
