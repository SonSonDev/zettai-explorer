package com.sonson.zettaiexplorer.ui.gallery

import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.domain.FileType
import androidx.compose.ui.state.ToggleableState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.CollectionSummary
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.GalleryCollection
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.FolderScope
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.SectionFolders
import com.sonson.zettaiexplorer.domain.GalleryFolder
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.collectionEntries
import com.sonson.zettaiexplorer.domain.collectionSummaries
import com.sonson.zettaiexplorer.domain.folderOf
import com.sonson.zettaiexplorer.domain.galleryEntries
import com.sonson.zettaiexplorer.domain.galleryFolders
import com.sonson.zettaiexplorer.domain.groupByDay
import com.sonson.zettaiexplorer.domain.refineGallery
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import com.sonson.zettaiexplorer.ui.settings.PickerState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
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
    /** Only the starred items. */
    val favouritesOnly: Boolean = false,
    /** Only the items carrying this tag. */
    val tagFilter: String? = null,
    /** How the timeline lays its pictures out, and how big they are; both are kept across launches. */
    val layout: GalleryLayout = GalleryLayout.Grid,
    val density: GalleryDensity = GalleryDensity.Normal,
    /** The timeline, or the list of folders that hold media. */
    val view: GalleryView = GalleryView.Timeline,
    /** The folder whose media the timeline shows (opened from the folders view); null for all of them. */
    val folder: String? = null,
    /** The folders holding the media that pass the filters, whichever [folder] is open. */
    val folders: List<GalleryFolder> = emptyList(),
    /** Every collection, kept up to date from the database. */
    val collections: List<GalleryCollection> = emptyList(),
    /** One summary per collection (count and cover of what passes the filters), for the Collections view. */
    val summaries: List<CollectionSummary> = emptyList(),
    /** The collection whose media the timeline shows (opened from the Collections view); null for all of them. */
    val collection: Long? = null,
    /** Folders selected in the Folders view, to add to a collection. */
    val folderSelection: Set<String> = emptySet(),
    /** The selected items are about to go to the trash: the dialog is shown. */
    val confirmDelete: Boolean = false,
    val dialog: GalleryDialog? = null,
    /** The folder picker, open while a folder is being added to the collection being managed. */
    val picker: PickerState? = null,
    /** The folder picker is open to choose where the selection goes: moved ([ClipboardMode.Cut]) or copied. Null when it serves a collection. */
    val transfer: ClipboardMode? = null,
    /** The last folders a move or a copy went to, newest first, those that still exist: shortcuts in the picker. */
    val recentDestinations: List<String> = emptyList(),
    /** The media shown (those of [folder] or [collection] when one is open), newest first. */
    val entries: List<FileEntry> = emptyList(),
    val groups: List<DayGroup> = emptyList(),
    /** Paths selected; non-empty means "selection mode". */
    val selection: Set<String> = emptySet(),
    /** Every starred path and every tagged path, kept up to date from the database. */
    val favourites: Set<String> = emptySet(),
    val tags: Map<String, List<String>> = emptyMap(),
    /** The tag dialog is open for the selection. */
    val tagging: Boolean = false,
    /** The vault is open (the panel offers "vault only"), and only its pictures are listed. */
    val vaultOpen: Boolean = false,
    val vaultOnly: Boolean = false,

    /** The paths shown that are in the vault. */
    val vaultPaths: Set<String> = emptySet(),
) {
    /** The selection holds something of the vault: it is not shared, moved, copied or trashed from here. */
    val selectionConfined: Boolean get() = selection.any { it in vaultPaths }

    val selecting: Boolean get() = selection.isNotEmpty()

    val selectingFolders: Boolean get() = folderSelection.isNotEmpty()

    /** A timeline of media is on screen (all of them, or the ones of a folder or a collection), not a list of folders or collections. */
    val showsTimeline: Boolean get() = (view == GalleryView.Timeline || folder != null || collection != null)

    /** The collection open in the timeline, when it still exists. */
    val openCollection: GalleryCollection? get() = collection?.let { id -> collections.firstOrNull { it.id == id } }

    /** How many of the selected items carry [name]. */
    fun tagCarrying(name: String): Int = selection.count { path -> tags[path].orEmpty().any { sameTag(it, name) } }

    /** Every tag in use, sorted ignoring case. */
    val allTags: List<String> get() = tags.values.flatten().distinct().sortedBy { it.lowercase() }

    /** The selection is entirely starred: the star button then removes the stars instead of adding them. */
    val selectionStarred: Boolean get() = selection.isNotEmpty() && selection.all { it in favourites }

    /** The check state of [name] in the tag dialog: on when every selected item carries it, a dash when only some do. */
    fun tagCheck(name: String): ToggleableState {
        val carrying = selection.count { path -> tags[path].orEmpty().any { sameTag(it, name) } }
        return when (carrying) {
            0 -> ToggleableState.Off
            selection.size -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        }
    }
}

/** What one pass of filtering produces. */
private class Shown(
    val folder: String?,
    val collection: Long?,
    val folders: List<GalleryFolder>,
    val summaries: List<CollectionSummary>,
    val entries: List<FileEntry>,
    val groups: List<DayGroup>,
)

/** One-shot messages for the screen (snackbars). */
sealed interface GalleryEvent {
    data class DeleteFailed(val count: Int) : GalleryEvent

    /** The selected folders were added to the collection named [name]. */
    data class AddedToCollection(val name: String) : GalleryEvent

    /** [paths] are to be moved or copied into [destination]: the explorer does it (it asks about name clashes and shows the progress). */
    data class Transfer(val paths: List<String>, val destination: File, val mode: ClipboardMode) : GalleryEvent

    /** A move was asked into the folder the items are already in: nothing to do. */
    data object AlreadyThere : GalleryEvent
}

/**
 * The Gallery's timeline: reads the media index, drops what is gone from the disk, then filters, sorts and groups by day. The
 * excluded folders, the stars and the tags are followed live. The disk check is made once per read, not on every filter change.
 * Writes (stars, tags, the trash) run on [operationScope] so they finish if the screen is closed.
 */
class GalleryViewModel(
    private val index: MediaIndex,
    private val exclusions: ExclusionStore,
    private val favourites: FavouriteStore,
    private val tagStore: TagStore,
    private val operations: FileOperations,
    collectionStore: CollectionStore,
    volumes: VolumeSource,
    fileSource: FileSource,
    private val settings: SettingsStore,
    private val operationScope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val exists: (String) -> Boolean = { File(it).exists() },
    /** The folders each section reads from or leaves out; the Gallery's are applied on top of the global exclusions. */
    sectionFolders: Flow<SectionFolders> = flowOf(SectionFolders()),
    /** The vault's files for the Gallery, none while it is closed. */
    vaultFiles: Flow<List<File>> = flowOf(emptyList()),
    /** Goes up when a background move ends. */
    moved: Flow<Int> = emptyFlow(),
    /** Whether the vault is open, and every file it holds (for "vault only"). */
    private val vaultOpen: Flow<Boolean> = flowOf(false),
    vaultAll: Flow<List<File>> = flowOf(emptyList()),
) : ViewModel() {
    private val _state = MutableStateFlow(GalleryState())
    val state: StateFlow<GalleryState> = _state.asStateFlow()

    private val _events = Channel<GalleryEvent>(Channel.BUFFERED)
    val events: Flow<GalleryEvent> = _events.receiveAsFlow()

    private var present: List<IndexedMedia> = emptyList()
    private var excluded: Set<String> = emptySet()
    private var scope: FolderScope = FolderScope.Unrestricted
    private var sections = SectionFolders()
    private var loaded = false
    private var vaultMedia: List<IndexedMedia> = emptyList()

    // "Vault only" is a choice of the moment: it ends with the vault, which leaves nothing behind.
    private val onlyChosen = MutableStateFlow(false)
    private val vaultOnly = combine(vaultOpen, onlyChosen) { open, chosen -> open && chosen }

    fun setVaultOnly(only: Boolean) {
        onlyChosen.value = only
        _state.update { it.copy(selection = emptySet()) }
    }

    /** The collections (declared after the fields publish() reads, because it publishes as soon as it is built): the list, the dialogs that make and edit them, and the folder picker. */
    internal val collections = GalleryCollectionsController(
        state = _state,
        events = _events,
        store = collectionStore,
        picker = FolderPickerModel(volumes, fileSource, viewModelScope, dispatcher, makeFolder = operations::createFolder),
        scope = viewModelScope,
        operationScope = operationScope,
        republish = { viewModelScope.launch { publish() } },
    )

    init {
        // The first value is the count so far, not a move.
        viewModelScope.launch { moved.drop(1).collect { if (loaded) refresh() } }
        viewModelScope.launch {
            vaultOpen.collect { open ->
                if (!open) onlyChosen.value = false
                _state.update { it.copy(vaultOpen = open) }
            }
        }
        viewModelScope.launch {
            vaultOnly.collect { only ->
                _state.update { it.copy(vaultOnly = only) }
                publish()
            }
        }
        viewModelScope.launch {
            combine(vaultOnly, vaultFiles, vaultAll) { only, chosen, everything -> if (only) everything else chosen }.collect { files ->
                vaultMedia = withContext(dispatcher) {
                    files.mapNotNull { file ->
                        val type = fileTypeOf(file.name, false)
                        if (type != FileType.Image && type != FileType.Gif && type != FileType.Video) return@mapNotNull null
                        IndexedMedia(file.path, file.name, type, file.length(), file.lastModified())
                    }
                }
                _state.update { it.copy(vaultPaths = vaultMedia.mapTo(HashSet()) { media -> media.path }) }
                publish()
            }
        }
        viewModelScope.launch {
            combine(exclusions.paths, sectionFolders) { paths, folders -> paths to folders }.collect { (paths, folders) ->
                excluded = paths.toSet()
                sections = folders
                scope = folders.scope(FolderSection.Gallery, paths)
                publish()
            }
        }
        viewModelScope.launch {
            settings.recentDestinations.collect { paths ->
                val existing = withContext(dispatcher) { paths.filter { File(it).isDirectory } }
                _state.update { it.copy(recentDestinations = existing) }
            }
        }
        viewModelScope.launch { settings.galleryLayout.collect { layout -> _state.update { it.copy(layout = layout) } } }
        viewModelScope.launch { settings.galleryDensity.collect { density -> _state.update { it.copy(density = density) } } }
        viewModelScope.launch {
            favourites.paths.collect { paths ->
                _state.update { it.copy(favourites = paths.toSet()) }
                publish()
            }
        }
        viewModelScope.launch {
            tagStore.tagsByPath.collect { tags ->
                _state.update { it.copy(tags = tags) }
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

    fun setFilter(filter: GalleryFilter) = change { it.copy(filter = filter) }

    /** The layout and the density are settings: written in the background, read back into the state. */
    fun setLayout(layout: GalleryLayout) {
        operationScope.launch { settings.setGalleryLayout(layout) }
    }

    fun setDensity(density: GalleryDensity) {
        operationScope.launch { settings.setGalleryDensity(density) }
    }

    fun toggleFavouritesOnly() = change { it.copy(favouritesOnly = !it.favouritesOnly) }

    /** Shows only [tag], or everything again when it is the tag already shown. */
    fun toggleTagFilter(tag: String) = change { it.copy(tagFilter = if (it.tagFilter?.let { shown -> sameTag(shown, tag) } == true) null else tag) }

    private fun change(edit: (GalleryState) -> GalleryState) {
        _state.update(edit)
        viewModelScope.launch { publish() }
    }

    fun setView(view: GalleryView) =
        change { it.copy(view = view, folder = null, collection = null, selection = emptySet(), folderSelection = emptySet()) }

    fun openFolder(path: String) = change { it.copy(folder = path, selection = emptySet(), folderSelection = emptySet()) }

    fun closeFolder() = change { it.copy(folder = null, selection = emptySet()) }

    fun openCollection(id: Long) = change { it.copy(collection = id, selection = emptySet()) }

    fun closeCollection() = change { it.copy(collection = null, selection = emptySet()) }

    // Selection ---------------------------------------------------------------------------------------------------------

    fun toggleSelection(path: String) = _state.update {
        it.copy(selection = if (path in it.selection) it.selection - path else it.selection + path)
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet(), tagging = false) }

    fun selectAll() = _state.update { it.copy(selection = it.entries.mapTo(HashSet()) { entry -> entry.path }) }

    /** Stars the selection, or removes the stars when everything selected is starred. Leaves selection mode. */
    fun toggleFavourite() {
        val current = _state.value
        val paths = current.selection.toList()
        if (paths.isEmpty()) return
        val remove = current.selectionStarred
        _state.update { it.copy(selection = emptySet()) }
        operationScope.launch { if (remove) favourites.remove(paths) else favourites.add(paths) }
    }

    fun openTagDialog() = _state.update { if (it.selecting) it.copy(tagging = true) else it }

    /** Closing the dialog leaves selection mode, like the star button. */
    fun closeTagDialog() = _state.update { it.copy(tagging = false, selection = emptySet()) }

    /** Adds [name] to the whole selection, or removes it when every selected item already carries it. */
    fun toggleTag(name: String) {
        val current = _state.value
        val paths = current.selection.toList()
        if (paths.isEmpty()) return
        val all = paths.all { path -> current.tags[path].orEmpty().any { sameTag(it, name) } }
        operationScope.launch { if (all) tagStore.remove(paths, name) else tagStore.add(paths, name) }
    }

    /** A tag typed in the dialog's field goes on the whole selection. */
    fun createTag(typed: String) {
        val paths = _state.value.selection.toList()
        if (paths.isEmpty()) return
        operationScope.launch { tagStore.add(paths, typed) }
    }

    /** Opens the folder picker to choose where the selected items go ([mode] Cut moves them, Copy copies them). */
    fun requestTransfer(mode: ClipboardMode) {
        if (_state.value.selection.isEmpty()) return
        _state.update { it.copy(transfer = mode) }
        collections.openPicker()
    }

    fun cancelTransfer() {
        _state.update { it.copy(transfer = null) }
        collections.closePicker()
    }

    /** The folder shown in the picker is the destination: hands the selection over and leaves selection mode. Nothing from the list of storages. */
    fun confirmTransfer() {
        val current = _state.value
        val mode = current.transfer ?: return
        if (current.selectionConfined) return
        val destination = current.picker?.dir ?: return
        // A file already in the destination has nothing to move; a copy into its own folder makes a duplicate, as in the explorer.
        val paths = current.selection.toList().filter { mode == ClipboardMode.Copy || File(it).parentFile?.path != destination.path }
        _state.update { it.copy(transfer = null, selection = emptySet()) }
        collections.closePicker()
        operationScope.launch { settings.addRecentDestination(destination.path) }
        viewModelScope.launch { _events.send(if (paths.isEmpty()) GalleryEvent.AlreadyThere else GalleryEvent.Transfer(paths, destination, mode)) }
    }

    /** Asks before anything is deleted: the dialog's confirm button calls [deleteSelection]. */
    fun requestDelete() {
        if (_state.value.selection.isEmpty()) return
        _state.update { it.copy(confirmDelete = true) }
    }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = false) }

    /** The selected items go to the trash; the index is told so they leave the Gallery. */
    fun deleteSelection() {
        val paths = _state.value.selection.toList()
        if (paths.isEmpty() || _state.value.selectionConfined) return
        _state.update { it.copy(selection = emptySet(), confirmDelete = false) }
        operationScope.launch {
            val items = operations.delete(paths)
            if (items.isEmpty()) _events.send(GalleryEvent.DeleteFailed(paths.size))
            index.rescan(paths)
            refresh()
        }
    }

    private suspend fun publish() {
        val snapshot = _state.value
        val shown = withContext(dispatcher) {
            val inVault = vaultMedia.mapTo(HashSet()) { it.path }
            val all = galleryEntries((if (snapshot.vaultOnly) emptyList() else present) + vaultMedia, snapshot.filter, emptySet(), scope.allowing(inVault)) { true }
            val refined = refineGallery(all, snapshot.favourites, snapshot.tags, snapshot.favouritesOnly, snapshot.tagFilter)
            val folders = galleryFolders(refined)
            // A folder that no longer holds anything that passes the filters is closed: the list would only be empty.
            val folder = snapshot.folder?.takeIf { open -> folders.any { it.path == open } }
            // A collection that was deleted is no longer open; one that merely holds nothing passing the filters stays open, empty.
            val collection = snapshot.openCollection
            val list = when {
                folder != null -> refined.filter { folderOf(it.path) == folder }
                collection != null -> collectionEntries(refined, collection)
                else -> refined
            }
            Shown(folder, collection?.id, folders, collectionSummaries(refined, snapshot.collections), list, groupByDay(list, zone()))
        }
        // A selected item that left the list (deleted, filtered out) is no longer selected.
        val visible = shown.entries.mapTo(HashSet()) { it.path }
        _state.update {
            it.copy(
                loading = !loaded,
                folder = if (loaded) shown.folder else it.folder,
                collection = if (loaded) shown.collection else it.collection,
                folders = shown.folders,
                summaries = shown.summaries,
                entries = shown.entries,
                groups = shown.groups,
                selection = it.selection.filterTo(HashSet()) { path -> path in visible },
            )
        }
    }
}
