package com.sonson.zettaiexplorer.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveStatus
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker
import com.sonson.zettaiexplorer.data.files.OperationStatus
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteRunner
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.home.HomeCountSource
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.SectionFolders
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.canPasteInto
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.pathToExpand
import com.sonson.zettaiexplorer.domain.sortedWith
import com.sonson.zettaiexplorer.domain.volumeOf
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How long to wait after the last keystroke before starting a search scan. */
private const val SearchDebounceMillis = 250L

/**
 * Explorer state: listing, selection, clipboard. Quick operations (delete, rename) run on [operationScope] (the
 * application scope). A paste is handed to [runner] (WorkManager) once its name clashes are settled here; progress and
 * results come back through [tracker], so the paste keeps going if the screen is destroyed.
 */
class BrowserViewModel(
    private val source: FileSource,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    /** Where browsing starts: the root of the internal storage, also the fallback when a volume goes away. */
    private val startRoot: File,
    private val runner: PasteRunner,
    private val tracker: OperationTracker,
    private val volumes: VolumeSource,
    private val favourites: FavouriteStore,
    private val tags: TagStore,
    rules: RuleStore,
    exclusions: ExclusionStore,
    private val io: CoroutineDispatcher,
    /** Which entries the home shows, and in what order. */
    private val homeLayout: Flow<HomeLayout> = flowOf(HomeLayout.Default),
    /** Makes the counts of the home's tiles; null (tests) leaves them out. */
    private val homeCounter: HomeCountSource? = null,
    /** The folders each section reads from or leaves out. */
    sectionFolders: Flow<SectionFolders> = flowOf(SectionFolders()),
    /** Zip and the end of any archive job; null (tests) leaves them out. */
    archiveRunner: ArchiveRunner? = null,
    private val archiveTracker: ArchiveTracker? = null,
    /** The sort order and list/grid choice kept across launches; the default (tests) keeps nothing. */
    private val viewPrefs: BrowseViewPrefs = BrowseViewPrefs.None,
    /** The paths of the files opened lately, newest first (the home page lists a few); none in tests. */
    recents: Flow<List<String>> = flowOf(emptyList()),
    /** The first tab opens on the home page (tests); the app opens on the folders, the home being the page of a new tab. */
    startAtHome: Boolean = true,
) : ViewModel() {

    private val _state = MutableStateFlow(
        BrowserState(
            dir = startRoot,
            atRoot = true,
            root = startRoot,
            roots = listOf(StorageRoot(startRoot.path, null, primary = true)),
            treeExpanded = setOf(startRoot.path),
            home = startAtHome,
        ),
    )
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private val _events = Channel<BrowserEvent>(Channel.BUFFERED)
    val events: Flow<BrowserEvent> = _events.receiveAsFlow()

    private val pasteFlow = PasteCoordinator(_state, _events, operations, runner, tracker, viewModelScope, { canPaste(it) }, { load() })

    private val archiveFlow =
        if (archiveRunner != null && archiveTracker != null) ArchiveCoordinator(_state, _events, archiveRunner, archiveTracker, viewModelScope) { load() } else null

    private val stars = FavouriteCoordinator(_state, favourites, viewModelScope, operationScope) { load() }

    private val tagFlow = TagCoordinator(_state, tags, viewModelScope, operationScope) { load() }
    private val listings = ResultListings(source)
    private val ruleSaving = RuleSaveCoordinator(_state, _events, rules, operationScope)
    private val tree = FolderTreeLoader(_state, source, viewModelScope)
    private val renaming = RenameCoordinator(_state, _events, operations, operationScope) { load() }
    private val newFolders = NewFolderCoordinator(_state, _events, operations, operationScope) { load() }
    private val goToPath = GoToPathCoordinator(_state, viewModelScope, io) { open(it) }
    private val propertiesFlow = PropertiesCoordinator(_state, source, viewModelScope)
    private val deleting = DeleteCoordinator(_state, _events, operations, operationScope) { load() }
    private val tabs = TabCoordinator(_state, startRoot, { searchJob?.cancel() }, { load() }, { refreshHome() })

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var homeJob: Job? = null

    /** The entries remembered for the batch rename page, by the number it was opened with. */
    private val batches = HashMap<Long, List<FileEntry>>()

    init {
        load()
        viewModelScope.launch {
            // Read once: later changes come from this screen, so there is nothing to follow.
            val sort = viewPrefs.sort.first()
            val grid = viewPrefs.grid.first()
            _state.update { it.copy(sort = sort, viewMode = if (grid) ViewMode.Grid else ViewMode.List) }
            load()
        }
        refreshVolumes()
        refreshHome()
        viewModelScope.launch { homeLayout.collect { layout -> _state.update { it.copy(homeLayout = layout) } } }
        viewModelScope.launch {
            recents.collect { paths ->
                val present = source.entriesOf(paths.take(HomeRecentCandidates)).filterNot { it.missing }.take(HomeRecentCount)
                _state.update { it.copy(homeRecents = present) }
            }
        }
        viewModelScope.launch {
            // A scan in progress or shown is redone when the list of excluded folders changes.
            exclusions.paths.collect { paths ->
                val changed = paths.toSet() != _state.value.excluded
                _state.update { it.copy(excluded = paths.toSet()) }
                if (changed && _state.value.inResults && !_state.value.favouritesView) load()
            }
        }
        viewModelScope.launch {
            // A type view is redone when the folders of its section change.
            sectionFolders.collect { folders ->
                val changed = folders != _state.value.sections
                _state.update { it.copy(sections = folders) }
                if (changed && _state.value.inResults && _state.value.typeFilter != null) load()
            }
        }
        viewModelScope.launch {
            // One banner for the paste and for an archive job (a zip, an extraction): whichever runs.
            combine(tracker.status, archiveTracker?.status ?: flowOf(ArchiveStatus.Idle)) { paste, archive ->
                (paste as? OperationStatus.Running)?.progress ?: (archive as? ArchiveStatus.Running)?.progress
            }.collect { progress -> _state.update { it.copy(progress = progress) } }
        }
    }

    fun open(dir: File) {
        _state.update {
            // Browsing a folder of another volume makes that volume the current root (path bar, Back, tree).
            val root = volumeOf(it.roots, dir)?.dir ?: it.root
            it.copy(
                dir = dir,
                root = root,
                atRoot = dir == root,
                selection = emptySet(),
                reveal = null,
                typeFilter = null,
                favouritesView = false,
                home = false,
                fromHome = false,
                searchOpen = false,
                query = "",
                // The tree follows the folder being browsed: it opens the steps down to it.
                treeExpanded = it.treeExpanded + pathToExpand(root, dir),
            )
        }
        load()
    }

    /**
     * Re-reads the mounted volumes (at start, on resume, on refresh). If the volume being browsed is gone, browsing
     * falls back to the internal storage rather than showing a folder that no longer exists.
     */
    fun refreshVolumes() {
        viewModelScope.launch {
            val mounted = withContext(io) { volumes.roots() }.ifEmpty { listOf(StorageRoot(startRoot.path, null, true)) }
            val before = _state.value
            if (mounted == before.roots) return@launch
            _state.update { it.copy(roots = mounted) }
            when {
                mounted.none { it.path == before.root.path } -> open(startRoot)
                before.inTypeView || before.favouritesView -> load() // a card came or went: scan again
                else -> tree.refresh()
            }
        }
    }

    /** Opens or closes a folder of the tree (a chevron tap) without leaving the folder being browsed. */
    fun toggleTreeNode(path: String) = tree.toggle(path)

    /** Lists every file of [filter] on every mounted volume (a scan; see `FileSource.scan`). */
    fun openType(filter: TypeFilter) {
        searchJob?.cancel()
        _state.update {
            it.copy(typeFilter = filter, favouritesView = false, selection = emptySet(), reveal = null, searchOpen = false, query = "", fromHome = it.home, home = false)
        }
        load()
    }

    /** Lists the starred files and folders, missing ones included (greyed). */
    fun openFavourites() {
        searchJob?.cancel()
        _state.update {
            it.copy(favouritesView = true, typeFilter = null, selection = emptySet(), reveal = null, searchOpen = false, query = "", fromHome = it.home, home = false)
        }
        load()
    }

    /** The home page's search field: opens the search over the whole volume the tab was browsing. */
    fun searchFromHome() {
        open(_state.value.root)
        openSearch()
    }

    /** The Explorer tab, tapped while the home page is shown: back to the folder the tab was in. */
    fun leaveHome() {
        if (_state.value.home) open(_state.value.dir)
    }

    /** Shows the home page: every view, search and selection is left, and the counts are made again. */
    fun goHome() {
        searchJob?.cancel()
        _state.update {
            it.copy(home = true, fromHome = false, typeFilter = null, favouritesView = false, searchOpen = false, query = "", selection = emptySet(), reveal = null)
        }
        refreshHome()
    }

    // --- tabs ---

    fun newTab() = tabs.open()

    fun selectTab(index: Int) = tabs.select(index)

    fun closeTab(index: Int) = tabs.close(index)

    /** Counts what each tile holds (the media index, the database, the trash); the tiles fill in as soon as it is done. */
    fun refreshHome() {
        val counter = homeCounter ?: return
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            val counts = counter.count()
            _state.update { it.copy(homeCounts = counts) }
        }
    }

    // --- favourites ---

    /** The star button of the selection bar: stars the selection, or unstars it when it is all starred. */
    fun toggleFavourite() = stars.toggleSelection()

    /** A starred file that is gone was tapped: tell the screen, which offers to drop the star. */
    fun reportMissing(path: String) {
        viewModelScope.launch { _events.send(BrowserEvent.FavouriteMissing(path)) }
    }

    fun removeFavourite(path: String) = stars.remove(path)

    // --- sort rules ---

    fun openRuleDialog() = ruleSaving.open()

    fun setRuleName(text: String) = ruleSaving.setName(text)

    fun setRuleDestination(text: String) = ruleSaving.setDestination(text)

    fun confirmRule() = ruleSaving.confirm()

    fun dismissRule() = ruleSaving.dismiss()

    /** Copies [paths] into [destination] through the explorer's paste (clashes asked, background job); the Gallery's "Copy to". */
    fun copyInto(paths: List<String>, destination: File) = pasteFlow.pasteInto(Clipboard(paths, ClipboardMode.Copy), destination)

    /** Moves each key of [moves] into its folder (the tidy page): one background job, nothing asked. */
    fun moveEach(moves: Map<String, File>) = pasteFlow.moveEach(moves)

    /** Moves [paths] into [destination] through the explorer's paste (clashes asked, background job; a confirmed rule run, the Gallery's "Move to"). */
    fun moveInto(paths: List<String>, destination: File) = pasteFlow.pasteInto(Clipboard(paths, ClipboardMode.Cut), destination)

    // --- tags ---

    fun openTagDialog() = tagFlow.openDialog()

    fun closeTagDialog() = tagFlow.closeDialog()

    fun toggleTag(name: String) = tagFlow.toggle(name)

    fun createTag(typed: String) = tagFlow.create(typed)

    // --- search ---

    fun openSearch() = _state.update { it.copy(searchOpen = true) }

    /** Closes the search and shows the folder or type view it started from. */
    fun closeSearch() {
        searchJob?.cancel()
        _state.update { it.copy(searchOpen = false, query = "", selection = emptySet()) }
        load()
    }

    /** Keeps the typed text at once; the scan starts [SearchDebounceMillis] after the last keystroke (none for empty text). */
    fun setQuery(text: String) {
        _state.update { it.copy(query = text, selection = emptySet()) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (!SearchQuery.of(text).isEmpty) delay(SearchDebounceMillis)
            load()
        }
    }

    /** Back: leaves selection mode first, then goes to the parent folder. False when there is nothing left to do. */
    fun up(): Boolean {
        val current = _state.value
        if (current.selecting) {
            clearSelection()
            return true
        }
        if (current.searchOpen) {
            closeSearch()
            return true
        }
        if (current.home) {
            // Like a browser: Back on a tab's home closes that tab; on the last tab the app is left.
            if (!current.hasTabs) return false
            closeTab(current.activeTab)
            return true
        }
        if (current.inTypeView || current.favouritesView) {
            if (current.fromHome) {
                goHome()
            } else {
                _state.update { it.copy(typeFilter = null, favouritesView = false) }
                load()
            }
            return true
        }
        if (current.atRoot) {
            goHome()
            return true
        }
        open(current.dir.parentFile?.takeIf { it.path.startsWith(current.root.path) } ?: current.root)
        return true
    }

    fun setSort(order: SortOrder) {
        _state.update { it.copy(sort = order) }
        viewModelScope.launch { viewPrefs.saveSort(order) }
        load()
    }

    fun toggleHidden() {
        _state.update { it.copy(showHidden = !it.showHidden) }
        load()
    }

    fun toggleViewMode() {
        val mode = if (_state.value.viewMode == ViewMode.List) ViewMode.Grid else ViewMode.List
        _state.update { it.copy(viewMode = mode) }
        viewModelScope.launch { viewPrefs.saveGrid(mode == ViewMode.Grid) }
    }

    fun refresh() {
        refreshVolumes()
        refreshHome()
        load()
    }

    // --- selection ---

    fun toggleSelection(path: String) = _state.update {
        it.copy(selection = if (path in it.selection) it.selection - path else it.selection + path)
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    /**
     * From a list of results (a type view, a search, the Favourites), opens the folder holding the one selected item and leaves it selected, so
     * it is easy to find. Nothing happens when the folder is gone (a favourite whose file was deleted).
     */
    fun showInFolder() {
        val path = _state.value.selection.singleOrNull() ?: return
        val folder = File(path).parentFile?.takeIf { it.isDirectory } ?: return
        open(folder)
        _state.update { it.copy(selection = setOf(path), reveal = path) }
    }

    /** The list has scrolled to the revealed item. */
    fun revealed() = _state.update { it.copy(reveal = null) }

    fun selectAll() = _state.update { state ->
        val entries = (state.listing as? Listing.Content)?.entries.orEmpty()
        state.copy(selection = entries.mapTo(LinkedHashSet()) { it.path })
    }

    // --- clipboard ---

    fun cut() = putOnClipboard(ClipboardMode.Cut)

    fun copy() = putOnClipboard(ClipboardMode.Copy)

    fun cancelClipboard() = _state.update { it.copy(clipboard = null) }

    private fun putOnClipboard(mode: ClipboardMode) = _state.update {
        if (it.selection.isEmpty()) it else it.copy(clipboard = Clipboard(it.selection.toList(), mode), selection = emptySet())
    }

    /** Whether "Paste here" does anything in the current folder (see [canPasteInto]). */
    fun canPaste(state: BrowserState = _state.value): Boolean {
        val clipboard = state.clipboard ?: return false
        if (state.inResults) return false // a list of results is not a folder
        return canPasteInto(state.dir, clipboard.paths.map(::File), clipboard.mode == ClipboardMode.Cut)
    }

    fun paste() = pasteFlow.paste()

    fun cancelOperation() {
        pasteFlow.cancel()
        archiveFlow?.cancel()
    }

    fun zip() = archiveFlow?.zip()

    /** Copies the selected pictures with [options], next to their originals, in the background. */
    fun processImages(options: ImageBatchOptions) = archiveFlow?.imagesOfSelection(options)

    /** The same for pictures chosen elsewhere (the Gallery). */
    fun processImages(paths: List<String>, options: ImageBatchOptions) = archiveFlow?.images(paths, options)

    fun resolveConflict(decision: ConflictDecision) = pasteFlow.resolveConflict(decision)

    // --- delete (asks first, then to the trash) ---

    fun requestDelete() = deleting.request()

    fun dismissDelete() = deleting.dismiss()

    fun deleteSelection() = deleting.deleteSelection()

    // --- rename (one file at a time; several at once on their own page) ---

    /** Remembers the selected entries, in list order, for the batch rename page and returns the number it is opened with. */
    fun openBatchRename(): Long {
        val state = _state.value
        val id = System.nanoTime()
        batches[id] = (state.listing as? Listing.Content)?.entries.orEmpty().filter { it.path in state.selection && !it.missing }
        return id
    }

    /** Remembers [entries] (picked somewhere else than the explorer, like the comics wall) for the batch rename page; returns its number. */
    fun openBatchRenameOf(entries: List<FileEntry>): Long {
        val id = System.nanoTime()
        batches[id] = entries
        return id
    }

    /** The entries of the batch [id], empty when it is unknown (the app was restarted since). */
    fun batchRenameEntries(id: Long): List<FileEntry> = batches[id].orEmpty()

    fun requestRename() = renaming.request()

    fun setRenameText(text: String) = renaming.setText(text)

    fun dismissRename() = renaming.dismiss()

    fun confirmRename() = renaming.confirm()

    fun requestGoToPath() = goToPath.request()

    fun setGoToPathText(text: String) = goToPath.setText(text)

    fun dismissGoToPath() = goToPath.dismiss()

    fun confirmGoToPath() = goToPath.confirm()

    fun requestProperties() = propertiesFlow.request()

    fun dismissProperties() = propertiesFlow.dismiss()

    fun requestNewFolder() = newFolders.request()

    fun requestNewFile() = newFolders.request(file = true)

    fun setNewFolderText(text: String) = newFolders.setText(text)

    fun dismissNewFolder() = newFolders.dismiss()

    fun confirmNewFolder() = newFolders.confirm()

    private fun load() {
        tree.refresh()
        loadJob?.cancel()
        val request = _state.value
        _state.update { it.copy(listing = Listing.Loading, scanning = false) }
        loadJob = viewModelScope.launch {
            if (request.favouritesView) {
                publish(listings.favourites(request), scanning = false)
                return@launch
            }
            if (request.searchActive && SearchQuery.of(request.query).hasTags) {
                publish(listings.tagged(request), scanning = false)
                return@launch
            }
            val filter = request.typeFilter
            if (request.inResults) {
                _state.update { it.copy(scanning = true) }
                // A type view looks where its section reads (every volume by default); a name search looks in the folder being browsed and below.
                val (roots, skipped) = request.scanPlan()
                val query = SearchQuery.of(request.query).takeIf { request.searchActive }
                source.scan(roots, filter, request.showHidden, query, skipped).collect { snapshot ->
                    val listing = when {
                        snapshot.entries.isNotEmpty() -> Listing.Content(snapshot.entries.sortedWith(request.sort))
                        snapshot.done -> Listing.Empty
                        else -> Listing.Loading
                    }
                    publish(listing, scanning = !snapshot.done)
                }
                return@launch
            }
            val listing = when (val result = source.list(request.dir, request.showHidden)) {
                is ListResult.Success ->
                    if (result.entries.isEmpty()) Listing.Empty
                    else Listing.Content(result.entries.sortedWith(request.sort))
                ListResult.NotADirectory -> Listing.NotADirectory
                ListResult.Unreadable -> Listing.Unreadable
            }
            publish(listing, scanning = false)
        }
    }

    /** Shows [listing]; drops selected paths that no longer exist in it (deleted, moved away, or another folder). */
    private fun publish(listing: Listing, scanning: Boolean) = _state.update { state ->
        val visible = (listing as? Listing.Content)?.entries?.mapTo(HashSet()) { it.path }.orEmpty()
        state.copy(
            listing = listing,
            scanning = scanning,
            selection = state.selection.filterTo(LinkedHashSet()) { it in visible },
        )
    }
}

/** How many recent files the home page lists, and how many it reads to find that many that still exist. */
private const val HomeRecentCount = 4
private const val HomeRecentCandidates = 12
