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
import com.sonson.zettaiexplorer.data.comic.ComicCollectionStore
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicCollection
import com.sonson.zettaiexplorer.domain.childrenOf
import com.sonson.zettaiexplorer.domain.comicsUnder
import com.sonson.zettaiexplorer.domain.trail
import com.sonson.zettaiexplorer.domain.isOrdered
import com.sonson.zettaiexplorer.domain.nudged
import com.sonson.zettaiexplorer.domain.uncollected
import com.sonson.zettaiexplorer.domain.visibleFor
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName
import com.sonson.zettaiexplorer.ui.browser.RenamePrompt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the screen tells the user once, in a snackbar. */
sealed interface ComicLibraryEvent {
    data class Trashed(val count: Int) : ComicLibraryEvent

    /** Comics of the vault were deleted for good (the trash lies outside the vault). */
    data class Erased(val count: Int) : ComicLibraryEvent
    data object RenameFailed : ComicLibraryEvent

    /** A collection with that name already exists in that place. */
    data object CollectionNameTaken : ComicLibraryEvent
}

/** How the wall is read: every comic in one list, through the collections (a collection, then what is in it), or only the comics that are in none. */
enum class ComicView { Flat, Collections, Uncollected }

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
        /** The rename dialog of the single picked comic, null when it is closed. */
        val rename: RenamePrompt? = null,
        /** The "move to the trash" question is open. */
        val confirmDelete: Boolean = false,
        /** The picked comics can be renamed or trashed: none of them is in the vault, whose files are not the app's to rename here. */
        val changeable: Boolean = true,
        /** How many of the picked comics lie in the vault: those are deleted for good, the others go to the trash. */
        val pickedInVault: Int = 0,
        val view: ComicView = ComicView.Flat,
        /** Only the collections worth showing: those holding a comic the wall lists, and the ones they sit in. */
        val collections: List<ComicCollection> = emptyList(),
        /** The collection being looked into (null: the top level); an id that no longer exists is dropped before it gets here. */
        val openCollection: Long? = null,
    ) : ComicLibraryState {
        /** How many comics of the library are in no collection: the "No collection" entry is only worth showing when some are. */
        val uncollectedCount: Int get() = collections.uncollected(all.map { it.path }).size

        /** The wall is read through the collections: only in the Collections view, with no reading state or tag narrowing it. */
        val grouped: Boolean get() = view == ComicView.Collections && status == ComicStatus.All && filter.isEmpty()

        /** Only the comics that are in no collection are listed. */
        val uncollectedOnly: Boolean get() = view == ComicView.Uncollected && status == ComicStatus.All && filter.isEmpty()

        /** The collections to list: those under the open one. */
        val shownCollections: List<ComicCollection> get() = if (grouped) collections.childrenOf(openCollection) else emptyList()

        /** The comics to list: with collections, those directly in the open collection (none at the top level, which lists collections only). */
        val shownComics: List<IndexedComic>
            get() = when {
                uncollectedOnly -> collections.uncollected(comics.map { it.path }).toSet().let { free -> comics.filter { it.path in free } }
                !grouped -> comics
                openCollection == null -> emptyList()
                else -> collections.firstOrNull { it.id == openCollection }?.let { open ->
                    // The user's order when they set one, else the wall's.
                    if (open.comicsOrdered) comics.associateBy { it.path }.let { byPath -> open.comics.mapNotNull(byPath::get) }
                    else open.comics.toSet().let { held -> comics.filter { it.path in held } }
                }.orEmpty()
            }

        /** Whether the user fixed by hand the order of what the wall lists here: the "Automatic order" button is only worth showing then. */
        val ordered: Boolean get() = grouped && collections.isOrdered(openCollection)

        /** The collections from the top level down to the open one. */
        val trail: List<ComicCollection> get() = collections.trail(openCollection)

        /** What a collection's cover shows: the first comic of the wall's order lying under it (null when it holds none), and how many. */
        fun coverOf(collection: ComicCollection): Pair<IndexedComic?, Int> {
            val under = collections.comicsUnder(collection.id)
            val here = comics.filter { it.path in under }
            return here.firstOrNull() to here.size
        }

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

        /** How many comics of the app carry [tag] already: a proposed tag that is in use elsewhere is shown first. */
        fun usedBy(tag: String): Int = tags.values.count { list -> list.any { sameTag(it, tag) } }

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
    /** Renames one comic without overwriting (see `FileOperations.rename`). */
    private val renameFile: suspend (String, String) -> RenameResult = { _, _ -> RenameResult.Failed },
    /** Moves comics to the trash (see `FileOperations.delete`). */
    private val trashFiles: suspend (List<String>) -> Unit = {},
    /** Deletes files for good: the comics of the vault, whose trash would lie outside it. */
    private val eraseFiles: suspend (List<String>) -> Unit = {},
    /** Tells the media index that these paths changed, so the wall does not lag behind the disk. */
    private val rescan: suspend (List<String>) -> Unit = {},
    private val inVault: (String) -> Boolean = { false },
    /** The comic collections; none when absent (tests of the plain wall). */
    private val collectionStore: ComicCollectionStore? = null,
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
    private val renamePrompt = MutableStateFlow<RenamePrompt?>(null)
    private val askDelete = MutableStateFlow(false)
    private val picks = combine(selection, renamePrompt, askDelete) { picked, rename, delete -> Picks(picked, rename, delete) }

    private data class Picks(val selection: Set<String>, val rename: RenamePrompt?, val confirmDelete: Boolean)

    private val _events = Channel<ComicLibraryEvent>(Channel.BUFFERED)
    val events: Flow<ComicLibraryEvent> = _events.receiveAsFlow()
    private val status = MutableStateFlow(ComicStatus.All)
    private val view = MutableStateFlow(ComicView.Flat)
    private val openId = MutableStateFlow<Long?>(null)
    private val collections: Flow<List<ComicCollection>> = collectionStore?.collections ?: flowOf(emptyList())

    private data class Extras(val vaultOpen: Boolean, val vaultOnly: Boolean, val view: ComicView, val open: Long?, val collections: List<ComicCollection>)

    private val fromFiles = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    private val marks = combine(progress, tags, filter, picks, fromFiles) { read, tagged, narrowed, picked, proposed ->
        Marks(read, tagged, narrowed, picked, proposed)
    }

    private data class Marks(
        val progress: Map<String, ComicProgress>,
        val tags: Map<String, List<String>>,
        val filter: Set<String>,
        val selection: Picks,
        val fromFiles: Map<String, List<String>>,
    )

    val state: StateFlow<ComicLibraryState> = combine(wall, failed, marks, status, combine(vaultOpen, vaultOnly, view, openId, collections) { open, only, v, at, held -> Extras(open, only, v, at, held) }) { listed, failed, marks, status, extras ->
        when {
            listed != null -> {
                val (all, order, short) = listed
                val shown = comicsOfStatus(comicsWithTags(all, marks.tags, marks.filter), marks.progress, status)
                // A collection with nothing to show (empty, or its comics out of sight) does not exist as far as the screen goes.
                val visible = extras.collections.visibleFor(all.mapTo(HashSet()) { it.path })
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
                    selection = marks.selection.selection.intersect(all.mapTo(HashSet()) { it.path }),
                    rename = marks.selection.rename,
                    confirmDelete = marks.selection.confirmDelete,
                    changeable = marks.selection.selection.none(inVault),
                    pickedInVault = marks.selection.selection.count(inVault),
                    fromFiles = marks.fromFiles,
                    vaultOpen = extras.vaultOpen,
                    vaultOnly = extras.vaultOnly,
                    view = extras.view,
                    collections = visible,
                    openCollection = extras.open?.takeIf { id -> visible.any { it.id == id } },
                )
            }
            failed -> ComicLibraryState.Failed
            else -> ComicLibraryState.Loading
        }
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.Eagerly, ComicLibraryState.Loading)

    init {
        // Inside a collection that stops being shown (its last comic left, the vault closed): back to the top, and stay there when it returns.
        viewModelScope.launch {
            state.collect { if (it is ComicLibraryState.Content && openId.value != null && it.openCollection == null) openId.value = null }
        }
    }

    fun setStatus(value: ComicStatus) {
        selection.value = emptySet()
        status.value = value
        // A reading state is a list of its own: it never reads through the collections.
        view.value = ComicView.Flat
    }

    /** Reads the wall through the collections, from the top level. */
    fun showCollections() {
        selection.value = emptySet()
        status.value = ComicStatus.All
        view.value = ComicView.Collections
        openId.value = null
    }

    /** Reads the wall as the comics that are in no collection: what is left to sort. */
    fun showUncollected() {
        selection.value = emptySet()
        status.value = ComicStatus.All
        view.value = ComicView.Uncollected
        openId.value = null
    }

    fun openCollection(id: Long?) {
        selection.value = emptySet()
        openId.value = id
    }

    /** One step up: the parent of the open collection, or the top level. */
    fun openParent() {
        val content = state.value as? ComicLibraryState.Content ?: return
        openCollection(content.trail.dropLast(1).lastOrNull()?.id)
    }

    fun renameCollection(id: Long, name: String) = launchStore { if (!it.rename(id, name)) _events.send(ComicLibraryEvent.CollectionNameTaken) }

    /** Puts [id] under [parent] (null: the top level). */
    fun moveCollection(id: Long, parent: Long?) = launchStore { if (!it.move(id, parent)) _events.send(ComicLibraryEvent.CollectionNameTaken) }

    /** Deletes [id] and what is below it (never a comic); the wall goes up if it was looking inside. */
    fun deleteCollection(id: Long) {
        val content = state.value as? ComicLibraryState.Content
        val inside = content?.trail?.any { it.id == id } == true
        val above = content?.trail?.firstOrNull { it.id == id }?.parentId
        launchStore {
            it.delete(id)
            if (inside) openId.value = above
        }
    }

    /** Moves [id] one place up or down among the collections shown here; the first move fixes the order of all of them by hand. */
    fun nudgeCollection(id: Long, up: Boolean) {
        val content = state.value as? ComicLibraryState.Content ?: return
        val visible = content.shownCollections.mapTo(HashSet()) { it.id }
        launchStore { store ->
            val whole = store.collections.first().childrenOf(content.openCollection).map { it.id }
            store.setOrder(whole.nudged(id, up, visible))
        }
    }

    /** Moves a comic of the open collection one place up or down among the ones shown; the first move fixes the order of all of them by hand. */
    fun nudgeComic(path: String, up: Boolean) {
        val content = state.value as? ComicLibraryState.Content ?: return
        val open = content.openCollection ?: return
        val visible = content.shownComics.mapTo(HashSet()) { it.path }
        launchStore { store ->
            val whole = store.collections.first().firstOrNull { it.id == open }?.comics ?: return@launchStore
            store.setComicOrder(open, whole.nudged(path, up, visible))
        }
    }

    /** Forgets the order set by hand here: collections by name, comics as the wall sorts them. */
    fun useAutomaticOrder() {
        val content = state.value as? ComicLibraryState.Content ?: return
        launchStore { it.clearOrder(content.openCollection) }
    }

    /** Puts the picked comics in [id]. */
    fun addPickedTo(id: Long) {
        val picked = selection.value.toList()
        launchStore { it.add(id, picked) }
        selection.value = emptySet()
    }

    /**
     * Makes a collection with the picked comics in it: inside the open collection, or at the top level. There is no way to make an empty
     * one: it would not be shown (see [ComicLibraryState.Content.collections]). A sibling that already has the name takes them instead.
     */
    fun addPickedToNew(name: String) {
        val picked = selection.value.toList()
        val parent = (state.value as? ComicLibraryState.Content)?.openCollection
        launchStore { store -> store.create(name, parent)?.let { store.add(it, picked) } }
        selection.value = emptySet()
    }

    /** Takes the picked comics out of the open collection (they stay on the wall, in none). */
    fun removePickedFromOpen() {
        val open = (state.value as? ComicLibraryState.Content)?.openCollection ?: return
        val picked = selection.value.toList()
        launchStore { it.remove(open, picked) }
        selection.value = emptySet()
    }

    private fun launchStore(block: suspend (ComicCollectionStore) -> Unit) {
        val store = collectionStore ?: return
        viewModelScope.launch { block(store) }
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
        val shown = (state.value as? ComicLibraryState.Content)?.shownComics.orEmpty()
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

    /** Gives one proposed tag to every picked comic whose file proposes it. */
    fun takeFileTag(tag: String) {
        val offered = (state.value as? ComicLibraryState.Content)?.offered ?: return
        val paths = offered.filterValues { tag in it }.keys.toList()
        if (paths.isNotEmpty()) viewModelScope.launch { addTag(paths, tag) }
    }

    fun createTag(typed: String) {
        val picked = (state.value as? ComicLibraryState.Content)?.selection?.toList().orEmpty()
        if (picked.isNotEmpty()) viewModelScope.launch { addTag(picked, typed) }
    }

    /** Opens the rename dialog for the single picked comic. */
    fun requestRename() {
        val path = selection.value.singleOrNull()?.takeIf { !inVault(it) } ?: return
        val name = File(path).name
        renamePrompt.value = RenamePrompt(path, name, name)
    }

    fun setRenameText(text: String) = renamePrompt.update { prompt ->
        prompt?.let {
            val problem = checkName(text.trim(), it.originalName)
            // "Unchanged" needs no message: the confirm button is simply disabled.
            it.copy(name = text, problem = problem.takeUnless { p -> p == NameProblem.Unchanged })
        }
    }

    fun dismissRename() = renamePrompt.update { null }

    fun confirmRename() {
        val prompt = renamePrompt.value ?: return
        val newName = prompt.name.trim()
        if (checkName(newName, prompt.originalName) != null) return
        viewModelScope.launch {
            when (val result = renameFile(prompt.path, newName)) {
                is RenameResult.Renamed -> {
                    renamePrompt.value = null
                    selection.value = emptySet()
                    rescan(listOf(prompt.path, result.newPath))
                    refresh()
                }
                is RenameResult.Invalid -> renamePrompt.update { it?.copy(problem = result.problem) }
                RenameResult.SourceMissing, RenameResult.Failed -> {
                    renamePrompt.value = null
                    _events.send(ComicLibraryEvent.RenameFailed)
                    refresh()
                }
            }
        }
    }

    /** Asks before the picked comics go to the trash (those of the vault are deleted for good, and the dialog says so). */
    fun requestDelete() {
        if (selection.value.isNotEmpty()) askDelete.value = true
    }

    fun dismissDelete() = askDelete.update { false }

    /** The files that would be moved to the trash, with their weight. */
    fun pickedSize(): Long = (state.value as? ComicLibraryState.Content)?.let { c -> c.all.filter { it.path in c.selection }.sumOf { it.sizeBytes } } ?: 0L

    /** What the batch rename page needs for the picked comics, in the order of the wall. */
    fun pickedEntries(): List<FileEntry> {
        val content = state.value as? ComicLibraryState.Content ?: return emptyList()
        if (!content.changeable) return emptyList()
        return content.comics.filter { it.path in content.selection }.map {
            FileEntry(it.path, File(it.path).name, FileType.Comic, it.sizeBytes, it.modifiedMillis)
        }
    }

    fun confirmDelete() {
        val paths = selection.value.toList()
        askDelete.value = false
        if (paths.isEmpty()) return
        viewModelScope.launch {
            val (inside, outside) = paths.partition(inVault)
            if (outside.isNotEmpty()) trashFiles(outside)
            if (inside.isNotEmpty()) eraseFiles(inside)
            selection.value = emptySet()
            rescan(outside)
            refresh()
            if (outside.isNotEmpty()) _events.send(ComicLibraryEvent.Trashed(outside.size))
            if (inside.isNotEmpty()) _events.send(ComicLibraryEvent.Erased(inside.size))
        }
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
