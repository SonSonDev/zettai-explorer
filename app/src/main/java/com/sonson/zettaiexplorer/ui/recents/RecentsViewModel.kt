package com.sonson.zettaiexplorer.ui.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.recents.RecentStore
import com.sonson.zettaiexplorer.domain.RecentDay
import com.sonson.zettaiexplorer.domain.RecentFile
import com.sonson.zettaiexplorer.domain.RecentKind
import com.sonson.zettaiexplorer.domain.groupRecents
import com.sonson.zettaiexplorer.domain.matchesKind
import java.io.File
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecentsState(
    /** False until the first list is known. */
    val loaded: Boolean = false,
    val kind: RecentKind = RecentKind.All,
    val groups: List<Pair<RecentDay, List<RecentFile>>> = emptyList(),
    /** How many files are remembered, whatever the filter. */
    val total: Int = 0,
    val confirmClear: Boolean = false,
    /** The moment the headings were counted from. */
    val now: Long = 0L,
)

/** The files opened lately under their day, with a filter by kind. A file that is gone is dropped from the list and forgotten. */
class RecentsViewModel(
    private val store: RecentStore,
    private val io: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {
    private val kind = MutableStateFlow(RecentKind.All)
    private val confirm = MutableStateFlow(false)

    val state: StateFlow<RecentsState> = combine(store.all, kind, confirm) { files, kind, confirm ->
        val present = files.filter { File(it.path).exists() }
        val missing = files.size - present.size
        if (missing > 0) viewModelScope.launch { store.forget(files.filter { f -> present.none { it.path == f.path } }.map { it.path }) }
        val now = clock()
        RecentsState(true, kind, groupRecents(present, now, zone()) { matchesKind(it.path, kind) }, present.size, confirm, now)
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecentsState())

    fun setKind(value: RecentKind) = kind.update { value }

    fun askClear() = confirm.update { true }

    fun dismissClear() = confirm.update { false }

    fun clear() {
        confirm.update { false }
        viewModelScope.launch { store.clear() }
    }
}
