package com.sonson.zettaiexplorer.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.home.HomeCountSource
import com.sonson.zettaiexplorer.domain.HomeCounts
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.StorageRoot
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What the home page shows: the layout the user chose, the counts on the tiles and the mounted volumes. */
data class HomeState(
    val layout: HomeLayout = HomeLayout.Default,
    val counts: HomeCounts = HomeCounts(),
    val roots: List<StorageRoot> = emptyList(),
)

/**
 * The home page: a grid of tiles that lead elsewhere. It owns no files and no selection; it only counts what each tile holds
 * (the media index, the database, the trash) and lists the mounted volumes, again each time the page is shown.
 */
class HomeViewModel(
    private val volumes: VolumeSource,
    /** Makes the counts of the tiles; null (tests) leaves them out. */
    private val counter: HomeCountSource?,
    layout: Flow<HomeLayout> = flowOf(HomeLayout.Default),
    private val io: CoroutineDispatcher,
    /** The internal storage, listed until the mounted volumes are known. */
    startRoot: File,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState(roots = listOf(StorageRoot(startRoot.path, null, primary = true))))
    val state: StateFlow<HomeState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch { layout.collect { chosen -> _state.update { it.copy(layout = chosen) } } }
        refresh()
    }

    /** Reads the volumes and the counts again; the tiles fill in as soon as each is known. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val mounted = withContext(io) { volumes.roots() }.ifEmpty { _state.value.roots }
            _state.update { it.copy(roots = mounted) }
            counter?.let { source -> _state.update { it.copy(counts = source.count()) } }
        }
    }
}
