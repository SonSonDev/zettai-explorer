package com.sonson.zettaiexplorer.ui.comics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicProgress
import com.sonson.zettaiexplorer.domain.comicsToContinue
import com.sonson.zettaiexplorer.domain.comicsWithTags
import com.sonson.zettaiexplorer.domain.sameTag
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ComicLibraryState {
    data object Loading : ComicLibraryState
    data object Failed : ComicLibraryState
    data class Content(
        val comics: List<IndexedComic>,
        val sort: ComicSort,
        val progress: Map<String, ComicProgress> = emptyMap(),
        val toContinue: List<IndexedComic> = emptyList(),
        /** The library before the tag filter. */
        val all: List<IndexedComic> = comics,
        /** The tags of every tagged path, and every tag in use anywhere in the app. */
        val tags: Map<String, List<String>> = emptyMap(),
        val filter: Set<String> = emptySet(),
        /** The paths picked to be tagged; empty when no selection is going on. */
        val selection: Set<String> = emptySet(),
    ) : ComicLibraryState {
        val selecting: Boolean get() = selection.isNotEmpty()

        /** Every tag in use in the app: what can be put on a comic. */
        val allTags: List<String> get() = tags.values.flatten().distinct().sortedBy { it.lowercase() }

        /** The tags the comics of the library carry, with how many carry each: what the wall can be narrowed by. */
        val libraryTags: Map<String, Int> get() = all.flatMap { tags[it.path].orEmpty() }.groupingBy { it }.eachCount()

        /** How many picked comics carry [tag]. */
        fun carrying(tag: String): Int = selection.count { path -> tags[path].orEmpty().any { sameTag(it, tag) } }
    }
}

/** The wall of every comic the library's folders hold. The index is read again on [refresh]; settings only filter and sort. */
class ComicLibraryViewModel(
    private val index: ComicIndex,
    folders: Flow<SectionFolders>,
    exclusions: Flow<Collection<String>>,
    sort: Flow<ComicSort>,
    private val saveSort: suspend (ComicSort) -> Unit,
    progress: Flow<Map<String, ComicProgress>>,
    tags: Flow<Map<String, List<String>>>,
    private val addTag: suspend (Collection<String>, String) -> Unit,
    private val removeTag: suspend (Collection<String>, String) -> Unit,
    io: CoroutineDispatcher,
    private val exists: (String) -> Boolean = { File(it).exists() },
) : ViewModel() {
    private val indexed = MutableStateFlow<List<IndexedComic>?>(null)
    private val failed = MutableStateFlow(false)

    private val wall = combine(indexed, folders, exclusions, sort) { all, sections, excluded, order ->
        all?.let { comicLibrary(it, sections.scope(FolderSection.Comics, excluded), order, exists) to order }
    }

    private val filter = MutableStateFlow<Set<String>>(emptySet())
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    private val marks = combine(progress, tags, filter, selection) { read, tagged, narrowed, picked -> Marks(read, tagged, narrowed, picked) }

    private data class Marks(
        val progress: Map<String, ComicProgress>,
        val tags: Map<String, List<String>>,
        val filter: Set<String>,
        val selection: Set<String>,
    )

    val state: StateFlow<ComicLibraryState> = combine(wall, failed, marks) { listed, failed, marks ->
        when {
            listed != null -> {
                val (all, order) = listed
                val shown = comicsWithTags(all, marks.tags, marks.filter)
                ComicLibraryState.Content(
                    comics = shown,
                    sort = order,
                    progress = marks.progress,
                    // A narrowed wall shows only what was asked for.
                    toContinue = if (marks.filter.isEmpty()) comicsToContinue(all, marks.progress) else emptyList(),
                    all = all,
                    tags = marks.tags,
                    filter = marks.filter,
                    // A picked comic that left the library is no longer picked.
                    selection = marks.selection.intersect(all.mapTo(HashSet()) { it.path }),
                )
            }
            failed -> ComicLibraryState.Failed
            else -> ComicLibraryState.Loading
        }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, ComicLibraryState.Loading)

    fun toggleFilter(tag: String) = filter.update { if (tag in it) it - tag else it + tag }

    fun clearFilter() = filter.update { emptySet() }

    fun toggleSelection(path: String) = selection.update { if (path in it) it - path else it + path }

    fun selectAll() {
        val shown = (state.value as? ComicLibraryState.Content)?.comics.orEmpty()
        selection.value = shown.mapTo(LinkedHashSet()) { it.path }
    }

    fun clearSelection() = selection.update { emptySet() }

    /** Adds [tag] to every picked comic, or removes it when they all carry it already. */
    fun toggleTag(tag: String) {
        val content = state.value as? ComicLibraryState.Content ?: return
        val picked = content.selection.toList()
        if (picked.isEmpty()) return
        viewModelScope.launch {
            if (content.carrying(tag) == picked.size) removeTag(picked, tag) else addTag(picked, tag)
        }
    }

    fun createTag(typed: String) {
        val picked = (state.value as? ComicLibraryState.Content)?.selection?.toList().orEmpty()
        if (picked.isNotEmpty()) viewModelScope.launch { addTag(picked, typed) }
    }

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
