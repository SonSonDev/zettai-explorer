package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.domain.namespaceOfNone
import com.sonson.zettaiexplorer.domain.noTagOf
import com.sonson.zettaiexplorer.domain.tagNamespace
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import com.sonson.zettaiexplorer.domain.asTagsInUse
import com.sonson.zettaiexplorer.domain.ComicStatus
import com.sonson.zettaiexplorer.domain.comicsOfStatus
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicProgress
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
        /** The library before the tag filter. */
        val all: List<IndexedComic> = comics,
        /** The tags of every tagged path, and every tag in use anywhere in the app. */
        val tags: Map<String, List<String>> = emptyMap(),
        val filter: Set<String> = emptySet(),
        val status: ComicStatus = ComicStatus.All,
        /** The titles leave out what is in brackets. */
        val shortTitles: Boolean = false,
        /** The paths picked to be tagged; empty when no selection is going on. */
        val selection: Set<String> = emptySet(),
        /** The tags each comic's own file proposes, for those that have been read. */
        val fromFiles: Map<String, List<String>> = emptyMap(),
        /** The vault is open (the panel offers "vault only"), and only its comics are listed. */
        val vaultOpen: Boolean = false,
        val vaultOnly: Boolean = false,
    ) : ComicLibraryState {
        val selecting: Boolean get() = selection.isNotEmpty()

        /** Every tag in use in the app: what can be put on a comic. */
        val allTags: List<String> get() = tags.values.flatten().distinct().sortedBy { it.lowercase() }

        /** The tags the comics of the library carry, with how many carry each: what the wall can be narrowed by. */
        val libraryTags: Map<String, Int> get() = all.flatMap { tags[it.path].orEmpty() }.groupingBy { it }.eachCount()

        /** For each picked comic, the tags its file writes that it does not carry yet. */
        val offered: Map<String, List<String>>
            get() = selection.associateWith { path ->
                // In the user's own words first, so a tag the comic already carries under its namespace is not offered again.
                asTagsInUse(fromFiles[path].orEmpty(), allTags).filter { proposed -> tags[path].orEmpty().none { sameTag(it, proposed) } }
            }.filterValues { it.isNotEmpty() }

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
    shortTitles: Flow<Boolean>,
    private val saveShortTitles: suspend (Boolean) -> Unit,
    progress: Flow<Map<String, ComicProgress>>,
    tags: Flow<Map<String, List<String>>>,
    private val addTag: suspend (Collection<String>, String) -> Unit,
    private val removeTag: suspend (Collection<String>, String) -> Unit,
    private val readFileTags: suspend (String) -> List<String>,
    io: CoroutineDispatcher,
    private val exists: (String) -> Boolean = { File(it).exists() },
    /** The vault's files for the comics, none while it is closed. */
    vaultFiles: Flow<List<File>> = flowOf(emptyList()),
    /** Whether the vault is open, and every file it holds (for "vault only"). */
    private val vaultOpen: Flow<Boolean> = flowOf(false),
    vaultAll: Flow<List<File>> = flowOf(emptyList()),
) : ViewModel() {
    private val indexed = MutableStateFlow<List<IndexedComic>?>(null)
    private val failed = MutableStateFlow(false)

    // "Vault only" is a choice of the moment: it ends with the vault, which leaves nothing behind.
    private val onlyChosen = MutableStateFlow(false)
    private val vaultOnly = combine(vaultOpen, onlyChosen) { open, chosen -> open && chosen }

    init {
        viewModelScope.launch { vaultOpen.collect { if (!it) onlyChosen.value = false } }
    }

    fun setVaultOnly(only: Boolean) {
        selection.value = emptySet()
        onlyChosen.value = only
    }

    private val vaultComics = combine(vaultOnly, vaultFiles, vaultAll) { only, chosen, everything -> if (only) everything else chosen }.map { files ->
        files.filter { it.name.endsWith(".cbz", ignoreCase = true) }.map { IndexedComic(it.path, it.length(), it.lastModified()) }
    }

    private val wall = combine(combine(indexed, vaultComics, vaultOnly) { all, hidden, only -> all?.let { (if (only) emptyList() else it) to hidden } }, folders, exclusions, sort, shortTitles) { found, sections, excluded, order, short ->
        found?.let { (all, hidden) ->
            val scope = sections.scope(FolderSection.Comics, excluded).allowing(hidden.mapTo(HashSet()) { it.path })
            Wall(comicLibrary(all + hidden, scope, order, short, exists), order, short)
        }
    }

    private data class Wall(val comics: List<IndexedComic>, val sort: ComicSort, val shortTitles: Boolean)

    private val filter = MutableStateFlow<Set<String>>(emptySet())
    private val selection = MutableStateFlow<Set<String>>(emptySet())
    private val status = MutableStateFlow(ComicStatus.All)

    private val fromFiles = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    private val marks = combine(progress, tags, filter, selection, fromFiles) { read, tagged, narrowed, picked, proposed ->
        Marks(read, tagged, narrowed, picked, proposed)
    }

    private data class Marks(
        val progress: Map<String, ComicProgress>,
        val tags: Map<String, List<String>>,
        val filter: Set<String>,
        val selection: Set<String>,
        val fromFiles: Map<String, List<String>>,
    )

    val state: StateFlow<ComicLibraryState> = combine(wall, failed, marks, status, combine(vaultOpen, vaultOnly) { open, only -> open to only }) { listed, failed, marks, status, vault ->
        when {
            listed != null -> {
                val (all, order, short) = listed
                val shown = comicsOfStatus(comicsWithTags(all, marks.tags, marks.filter), marks.progress, status)
                ComicLibraryState.Content(
                    comics = shown,
                    sort = order,
                    progress = marks.progress,
                    all = all,
                    tags = marks.tags,
                    filter = marks.filter,
                    status = status,
                    shortTitles = short,
                    // A picked comic that left the library is no longer picked.
                    selection = marks.selection.intersect(all.mapTo(HashSet()) { it.path }),
                    fromFiles = marks.fromFiles,
                    vaultOpen = vault.first,
                    vaultOnly = vault.second,
                )
            }
            failed -> ComicLibraryState.Failed
            else -> ComicLibraryState.Loading
        }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, ComicLibraryState.Loading)

    fun setStatus(value: ComicStatus) {
        selection.value = emptySet()
        status.value = value
    }

    fun toggleFilter(tag: String) = filter.update { chosen ->
        val none = namespaceOfNone(tag)
        when {
            tag in chosen -> chosen - tag
            // "None" and a tag of the same namespace would leave nothing: the last one asked for wins.
            none != null -> chosen.filterNot { tagNamespace(it) == none }.toSet() + tag
            else -> chosen - noTagOf(tagNamespace(tag)) + tag
        }
    }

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

    /** Reads what the picked comics' files write about themselves; called when the tag panel opens. */
    fun loadFileTags() {
        val picked = selection.value
        viewModelScope.launch {
            // Read each time: the file may have been replaced since.
            picked.forEach { path ->
                val read = readFileTags(path)
                fromFiles.update { it + (path to read) }
            }
        }
    }

    /** Gives every picked comic the tags its own file writes. */
    fun takeFileTags() {
        val offered = (state.value as? ComicLibraryState.Content)?.offered ?: return
        viewModelScope.launch {
            offered.forEach { (path, proposed) -> proposed.forEach { addTag(listOf(path), it) } }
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

    fun setShortTitles(short: Boolean) {
        viewModelScope.launch { saveShortTitles(short) }
    }

    fun setSort(sort: ComicSort) {
        viewModelScope.launch { saveSort(sort) }
    }
}
