package com.sonson.zettaiexplorer.ui.duplicates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.DuplicateFinder
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.domain.DuplicateGroup
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.keepOldestSelection
import com.sonson.zettaiexplorer.domain.toggledDuplicate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class DuplicatesState(
    /** The folder searched. */
    val folder: String = "",
    val scanning: Boolean = true,
    val filesSeen: Int = 0,
    val groups: List<DuplicateGroup> = emptyList(),
    /** Copies picked for the trash. Never every copy of a group. */
    val selected: Set<String> = emptySet(),
    /** The dialog that asks before the picked copies go to the trash. */
    val confirm: Boolean = false,
    /** Something went to the trash: the explorer's listing and the Gallery are out of date and must be read again when the screen closes. */
    val changed: Boolean = false,
) {
    /** The space the trash would free: the size of each group times the copies picked in it. */
    val freeable: Long get() = groups.sumOf { group -> group.sizeOf(group.files.count { it.path in selected }) }
}

sealed interface DuplicatesEvent {
    data class Deleted(val count: Int) : DuplicatesEvent

    /** [count] picked copies could not be moved to the trash; they stay in the list. */
    data class DeleteFailed(val count: Int) : DuplicatesEvent
}

/**
 * Looks for identical files under [folder] as soon as it exists, and cleans up what the user picks: the picked copies go to the trash
 * (restorable from the Trash screen). Nothing is picked for the user, and the last copy of a group cannot be picked. The trashing runs on the
 * application scope so it finishes if the screen is closed.
 */
class DuplicatesViewModel(
    private val folder: File,
    private val finder: DuplicateFinder,
    private val operations: FileOperations,
    private val exclusions: ExclusionStore,
    private val operationScope: CoroutineScope,
) : ViewModel() {
    private val _state = MutableStateFlow(DuplicatesState(folder = folder.path))
    val state: StateFlow<DuplicatesState> = _state.asStateFlow()

    private val _events = Channel<DuplicatesEvent>(Channel.BUFFERED)
    val events: Flow<DuplicatesEvent> = _events.receiveAsFlow()

    /** What went to the trash during this search: a later snapshot of the scan, which read the disk earlier, must not bring it back. */
    private val trashed = HashSet<String>()

    init {
        viewModelScope.launch {
            val excluded = exclusionsFor(listOf(folder), exclusions.paths.first())
            finder.find(folder, excluded).collect { scan ->
                _state.update { state ->
                    state.copy(
                        scanning = !scan.done,
                        filesSeen = scan.filesSeen,
                        groups = scan.groups
                            .map { group -> group.copy(files = group.files.filter { it.path !in trashed }) }
                            .filter { it.files.size > 1 },
                    )
                }
            }
        }
    }

    fun toggle(path: String) = _state.update { it.copy(selected = toggledDuplicate(it.groups, it.selected, path)) }

    /** Picks every copy but the oldest of every group found so far. */
    fun keepOldest() = _state.update { it.copy(selected = keepOldestSelection(it.groups)) }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    fun requestDelete() = _state.update { if (it.selected.isEmpty()) it else it.copy(confirm = true) }

    fun dismissDelete() = _state.update { it.copy(confirm = false) }

    fun confirmDelete() {
        val picked = _state.value.selected.toList()
        _state.update { it.copy(confirm = false) }
        if (picked.isEmpty()) return
        operationScope.launch {
            operations.delete(picked)
            val gone = picked.filterTo(HashSet()) { !File(it).exists() }
            trashed += gone
            _state.update { state ->
                val groups = state.groups
                    .map { group -> group.copy(files = group.files.filter { it.path !in gone }) }
                    .filter { it.files.size > 1 }
                state.copy(groups = groups, selected = state.selected - gone, changed = state.changed || gone.isNotEmpty())
            }
            _events.send(if (gone.size == picked.size) DuplicatesEvent.Deleted(gone.size) else DuplicatesEvent.DeleteFailed(picked.size - gone.size))
        }
    }
}
