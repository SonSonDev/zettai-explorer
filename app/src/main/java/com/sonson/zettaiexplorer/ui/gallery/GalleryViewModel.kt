package com.sonson.zettaiexplorer.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.galleryEntries
import com.sonson.zettaiexplorer.domain.groupByDay
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.ZoneId

/** What the Gallery shows: [entries] newest first, the same list cut into [groups] by day. */
data class GalleryState(
    /** True until the first list arrives; a later refresh keeps the old list on screen. */
    val loading: Boolean = true,
    val failed: Boolean = false,
    val filter: GalleryFilter = GalleryFilter.All,
    val entries: List<FileEntry> = emptyList(),
    val groups: List<DayGroup> = emptyList(),
)

/**
 * The Gallery's timeline: reads the media index, drops what is gone from the disk, then filters, sorts and groups by day. The
 * excluded folders are followed live. The disk check is made once per read, not on every filter change.
 */
class GalleryViewModel(
    private val index: MediaIndex,
    private val exclusions: ExclusionStore,
    private val dispatcher: CoroutineDispatcher,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val exists: (String) -> Boolean = { File(it).exists() },
) : ViewModel() {
    private val _state = MutableStateFlow(GalleryState())
    val state: StateFlow<GalleryState> = _state.asStateFlow()

    private var present: List<IndexedMedia> = emptyList()
    private var excluded: Set<String> = emptySet()
    private var loaded = false

    init {
        viewModelScope.launch {
            exclusions.paths.collect { paths ->
                excluded = paths.toSet()
                publish()
            }
        }
    }

    /** Reads the index again (the screen opened, or something changed). */
    fun refresh() {
        viewModelScope.launch {
            try {
                val media = index.all()
                present = withContext(dispatcher) { media.filter { exists(it.path) } }
                _state.update { it.copy(failed = false) }
            } catch (e: SecurityException) {
                present = emptyList()
                _state.update { it.copy(failed = true) }
            }
            loaded = true
            publish()
        }
    }

    fun setFilter(filter: GalleryFilter) {
        _state.update { it.copy(filter = filter) }
        viewModelScope.launch { publish() }
    }

    private suspend fun publish() {
        val filter = _state.value.filter
        val (entries, groups) = withContext(dispatcher) {
            val list = galleryEntries(present, filter, excluded) { true }
            list to groupByDay(list, zone())
        }
        _state.update { it.copy(loading = !loaded, entries = entries, groups = groups) }
    }
}
