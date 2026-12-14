package com.sonson.zettaiexplorer.ui.comics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicProgress
import com.sonson.zettaiexplorer.domain.comicsToContinue
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.SectionFolders
import com.sonson.zettaiexplorer.domain.comicLibrary
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ComicLibraryState {
    data object Loading : ComicLibraryState
    data object Failed : ComicLibraryState
    data class Content(
        val comics: List<IndexedComic>,
        val sort: ComicSort,
        val progress: Map<String, ComicProgress> = emptyMap(),
        val toContinue: List<IndexedComic> = emptyList(),
    ) : ComicLibraryState
}

/** The wall of every comic the library's folders hold. The index is read again on [refresh]; settings only filter and sort. */
class ComicLibraryViewModel(
    private val index: ComicIndex,
    folders: Flow<SectionFolders>,
    exclusions: Flow<Collection<String>>,
    sort: Flow<ComicSort>,
    private val saveSort: suspend (ComicSort) -> Unit,
    progress: Flow<Map<String, ComicProgress>>,
    io: CoroutineDispatcher,
    private val exists: (String) -> Boolean = { File(it).exists() },
) : ViewModel() {
    private val indexed = MutableStateFlow<List<IndexedComic>?>(null)
    private val failed = MutableStateFlow(false)

    private val wall = combine(indexed, folders, exclusions, sort) { all, sections, excluded, order ->
        all?.let { comicLibrary(it, sections.scope(FolderSection.Comics, excluded), order, exists) to order }
    }

    val state: StateFlow<ComicLibraryState> = combine(wall, failed, progress) { listed, failed, read ->
        when {
            listed != null -> ComicLibraryState.Content(listed.first, listed.second, read, comicsToContinue(listed.first, read))
            failed -> ComicLibraryState.Failed
            else -> ComicLibraryState.Loading
        }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, ComicLibraryState.Loading)

    /** Reads the index again. What is shown stays until the new list is there. */
    fun refresh() {
        viewModelScope.launch {
            try {
                failed.value = false
                indexed.value = index.all()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A permission or a provider that is not ready.
                failed.value = true
            }
        }
    }

    fun setSort(sort: ComicSort) {
        viewModelScope.launch { saveSort(sort) }
    }
}
