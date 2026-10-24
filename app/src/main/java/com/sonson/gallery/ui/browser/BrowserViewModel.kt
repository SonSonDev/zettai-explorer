package com.sonson.gallery.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.gallery.data.files.FileSource
import com.sonson.gallery.data.files.ListResult
import com.sonson.gallery.domain.FileEntry
import com.sonson.gallery.domain.SortOrder
import com.sonson.gallery.domain.sortedWith
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface Listing {
    data object Loading : Listing
    data object Empty : Listing
    data object NotADirectory : Listing
    data object Unreadable : Listing
    data class Content(val entries: List<FileEntry>) : Listing
}

data class BrowserState(
    val dir: File,
    val atRoot: Boolean,
    val sort: SortOrder = SortOrder(),
    val showHidden: Boolean = false,
    val listing: Listing = Listing.Loading,
)

class BrowserViewModel(
    private val source: FileSource,
    private val root: File,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowserState(dir = root, atRoot = true))
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun open(dir: File) {
        _state.update { it.copy(dir = dir, atRoot = dir == root) }
        load()
    }

    /** Goes to the parent folder; returns false when already at the root (let the system handle back). */
    fun up(): Boolean {
        val current = _state.value
        if (current.atRoot) return false
        open(current.dir.parentFile?.takeIf { it.path.startsWith(root.path) } ?: root)
        return true
    }

    fun setSort(order: SortOrder) {
        _state.update { it.copy(sort = order) }
        load()
    }

    fun toggleHidden() {
        _state.update { it.copy(showHidden = !it.showHidden) }
        load()
    }

    fun refresh() = load()

    private fun load() {
        loadJob?.cancel()
        val request = _state.value
        _state.update { it.copy(listing = Listing.Loading) }
        loadJob = viewModelScope.launch {
            val listing = when (val result = source.list(request.dir, request.showHidden)) {
                is ListResult.Success ->
                    if (result.entries.isEmpty()) Listing.Empty
                    else Listing.Content(result.entries.sortedWith(request.sort))
                ListResult.NotADirectory -> Listing.NotADirectory
                ListResult.Unreadable -> Listing.Unreadable
            }
            _state.update { it.copy(listing = listing) }
        }
    }
}
