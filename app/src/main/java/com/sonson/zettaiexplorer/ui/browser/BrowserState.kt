package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.ui.state.ToggleableState
import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileFacts
import com.sonson.zettaiexplorer.data.files.PasteResult
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.data.files.TrashedItem
import com.sonson.zettaiexplorer.data.files.TreeSize
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.HomeCounts
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.SectionFolders
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.section
import java.io.File
import kotlinx.coroutines.CompletableDeferred

sealed interface Listing {
    data object Loading : Listing
    data object Empty : Listing
    data object NotADirectory : Listing
    data object Unreadable : Listing
    data class Content(val entries: List<FileEntry>) : Listing
}

/** A name clash waiting for the user; the paste is suspended until [reply] is completed. */
data class ConflictPrompt(
    val name: String,
    val reply: CompletableDeferred<ConflictDecision>,
    /** The file already in the destination and the one being pasted; null when one of them could not be read. */
    val existing: FileFacts? = null,
    val incoming: FileFacts? = null,
    /** How many more clashes will be asked after this one ("apply to the others" only makes sense above zero). */
    val others: Int = 0,
)

/** The rename dialog: [problem] is shown under the field; null means the typed [name] looks fine. */
data class RenamePrompt(val path: String, val originalName: String, val name: String, val problem: NameProblem? = null)

/** The "New folder" dialog: [problem] is shown under the field; null means the typed [name] looks fine. */
data class NewFolderPrompt(val name: String = "", val problem: NameProblem? = null, val file: Boolean = false)

/** Why a typed path cannot be opened. */
enum class GoToProblem { Invalid, Outside, NotAFolder }

/** The "Go to path" dialog: [problem] is shown under the field. */
data class GoToPrompt(val text: String = "", val problem: GoToProblem? = null)

/** The properties dialog of [entry]; [size] is null while a folder's tree is still being measured. */
data class PropertiesInfo(val entry: FileEntry, val size: TreeSize? = null)

enum class ViewMode { List, Grid }

/**
 * What one tab shows: where it is and which view (home, folder, type, Favourites, search). Only this differs between tabs; the clipboard, the
 * paste progress, the sort and the database-backed data are shared. Like a browser tab, a new one starts at the home.
 */
data class TabView(
    val dir: File,
    val root: File,
    val atRoot: Boolean,
    val typeFilter: TypeFilter? = null,
    val favouritesView: Boolean = false,
    val home: Boolean = true,
    val fromHome: Boolean = false,
    val searchOpen: Boolean = false,
    val query: String = "",
    val treeExpanded: Set<String> = emptySet(),
)

data class BrowserState(
    val dir: File,
    val atRoot: Boolean,
    /** Root of the volume being browsed; the path bar starts here. */
    val root: File = dir,
    /** Every mounted volume (internal storage first). */
    val roots: List<StorageRoot> = emptyList(),
    val viewMode: ViewMode = ViewMode.List,
    /** Set while a type shortcut is shown: the listing is a scan of the whole storage, not the folder [dir]. */
    val typeFilter: TypeFilter? = null,
    /** The Favourites shortcut is shown: the listing is the starred paths, not a folder. */
    val favouritesView: Boolean = false,
    /** Every starred path, kept up to date from the database. */
    val favourites: Set<String> = emptySet(),
    /** The folders skipped by every scan, kept up to date from the database. */
    val excluded: Set<String> = emptySet(),
    /** The folders each section reads from or leaves out; a type view uses its section's. */
    val sections: SectionFolders = SectionFolders(),
    /** The tags of every tagged path, kept up to date from the database. */
    val tags: Map<String, List<String>> = emptyMap(),
    /** The tag dialog is open for the selection. */
    val tagging: Boolean = false,
    /** The "Save as rule" dialog of the current search. */
    val ruleDraft: RuleDraft? = null,
    /** A type scan is still walking the folders; the listing grows meanwhile. */
    val scanning: Boolean = false,
    /** A path the list scrolls to once it is listed (set by "Folder" in a list of results), then cleared. */
    val reveal: String? = null,
    /** The search field is open in the top bar; [query] is what it holds. */
    val searchOpen: Boolean = false,
    val query: String = "",
    val sort: SortOrder = SortOrder(),
    val showHidden: Boolean = false,
    val listing: Listing = Listing.Loading,
    /** Paths selected in this folder; non-empty means "selection mode". */
    val selection: Set<String> = emptySet(),
    val clipboard: Clipboard? = null,
    val progress: Progress? = null,
    val conflict: ConflictPrompt? = null,
    val confirmDelete: Boolean = false,
    val rename: RenamePrompt? = null,
    val newFolder: NewFolderPrompt? = null,
    val goTo: GoToPrompt? = null,
    val properties: PropertiesInfo? = null,
    /** Tablet folder tree: which folders are open, and the sub-folders listed so far for each. */
    val treeExpanded: Set<String> = emptySet(),
    val treeChildren: Map<String, List<File>> = emptyMap(),
    /** The home page (the grid of entries) is shown instead of a folder or a view; the browser starts there. */
    val home: Boolean = false,
    /** The type view or the Favourites was opened from the home: Back then returns to the home, not to the folder behind. */
    val fromHome: Boolean = false,
    /** Which entries the home, the drawer and the tablet pane show, and in what order. */
    val homeLayout: HomeLayout = HomeLayout.Default,
    /** The counts on the home's tiles; an entry with no count yet shows none. */
    val homeCounts: HomeCounts = HomeCounts(),
    /** The files opened lately that still exist, newest first, for the home page's short list. */
    val homeRecents: List<FileEntry> = emptyList(),
    /** The other tabs' views, in order; the entry at [activeTab] is stale (the live fields above are the active tab), see [tabViews]. */
    val tabs: List<TabView> = emptyList(),
    val activeTab: Int = 0,
) {
    /** The strip shows only from two tabs, so a single tab costs no height. */
    val hasTabs: Boolean get() = tabs.size >= 2

    val selecting: Boolean get() = selection.isNotEmpty()

    /** Back leaves this view instead of going to a parent folder. */
    val inTypeView: Boolean get() = typeFilter != null

    /** The listing comes from stored data (favourites, or a search naming tags) and must be rebuilt when that data changes. */
    val showsStoredResults: Boolean get() = favouritesView || (searchActive && SearchQuery.of(query).hasTags)

    /** The check state of [name] in the tag dialog: on when every selected item carries it, a dash when only some do. */
    fun tagCheck(name: String): ToggleableState {
        val carrying = selection.count { name in tags[it].orEmpty() }
        return when (carrying) {
            0 -> ToggleableState.Off
            selection.size -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        }
    }

    /** How many of the selected items carry [name]. */
    fun tagCarrying(name: String): Int = selection.count { name in tags[it].orEmpty() }

    /** Every tag in use, sorted ignoring case. */
    val allTags: List<String> get() = tags.values.flatten().distinct().sortedBy { it.lowercase() }

    /** The selection is entirely starred: the star button then removes the stars instead of adding them. */
    val selectionStarred: Boolean get() = selection.isNotEmpty() && selection.all { it in favourites }

    /** A name is being searched: the listing is the matches, not the content of [dir]. */
    val searchActive: Boolean get() = searchOpen && !SearchQuery.of(query).isEmpty

    /** The listing is a list of results (a type scan or a search) rather than a folder: nothing can be pasted into it. */
    val inResults: Boolean get() = inTypeView || favouritesView || searchActive
}

/** The selected paths in the order of the list on screen (a selection is a set, so its own order is the order of the taps). */
val BrowserState.selectedPathsInListOrder: List<String>
    get() {
        val shown = (listing as? Listing.Content)?.entries.orEmpty().map { it.path }.filter { it in selection }
        return shown + selection.filter { it !in shown }
    }

/** The internal storage's root, where the Downloads shortcut points even while another volume is browsed. */
val BrowserState.primaryDir: File get() = roots.firstOrNull { it.primary }?.dir ?: root

/** Name of the volume being browsed; null for the internal storage, which the UI names itself. */
val BrowserState.rootLabel: String? get() = roots.firstOrNull { it.path == root.path }?.label

/** One-shot messages for the screen (snackbars). */
sealed interface BrowserEvent {
    data class DeleteFailed(val count: Int) : BrowserEvent
    data object RenameFailed : BrowserEvent
    data object NewFolderFailed : BrowserEvent

    /** A new empty file was made: the screen opens it in the text editor. */
    data class NewFileCreated(val path: String) : BrowserEvent
    /** A rule's destination folder could not be created (or is a file). */
    data class DestinationUnavailable(val path: String) : BrowserEvent
    /** A sort rule was saved from the search. */
    data class RuleSaved(val name: String) : BrowserEvent
    /** A starred file was tapped but is gone; the snackbar offers to drop the star. */
    data class FavouriteMissing(val path: String) : BrowserEvent
    data class PasteCancelled(val done: Int, val total: Int) : BrowserEvent
    data class Pasted(val mode: ClipboardMode, val result: PasteResult) : BrowserEvent

    /** An archive job (a zip made here, or an extraction started in an archive screen) ended. */
    data class ArchiveFinished(val result: com.sonson.zettaiexplorer.data.archive.ArchiveResult) : BrowserEvent
}

/**
 * Where a scan of this state starts and which folders it skips. A type view reads where its section reads (the folders chosen for it, or
 * every volume) and skips the global exclusions and its own; a name search reads the folder being browsed and below, with the global ones.
 */
internal fun BrowserState.scanPlan(): Pair<List<File>, Set<String>> {
    val filter = typeFilter
    if (filter == null) {
        val starts = listOf(dir)
        return starts to exclusionsFor(starts, excluded)
    }
    return sections.scope(filter.section(), excluded).walk(roots.map { it.dir })
}

/** The active tab's view, read from the live fields. */
internal fun BrowserState.currentTab() = TabView(dir, root, atRoot, typeFilter, favouritesView, home, fromHome, searchOpen, query, treeExpanded)

/** Every tab's view, the active one taken from the live fields. Empty when there is a single tab that was never saved. */
val BrowserState.tabViews: List<TabView>
    get() = tabs.mapIndexed { index, tab -> if (index == activeTab) currentTab() else tab }

/** Shows [tab] in the live fields; the listing is read again by the caller, and the selection and one-shot reveal are dropped. */
internal fun BrowserState.showing(tab: TabView) = copy(
    dir = tab.dir,
    root = tab.root,
    atRoot = tab.atRoot,
    typeFilter = tab.typeFilter,
    favouritesView = tab.favouritesView,
    home = tab.home,
    fromHome = tab.fromHome,
    searchOpen = tab.searchOpen,
    query = tab.query,
    treeExpanded = tab.treeExpanded,
    selection = emptySet(),
    reveal = null,
    tagging = false,
    listing = Listing.Loading,
)

/** A new tab: opened at the home, like a browser's new-tab page. */
internal fun BrowserState.newTab(startRoot: File): BrowserState {
    val saved = tabViews.ifEmpty { listOf(currentTab()) }
    val fresh = TabView(dir = startRoot, root = startRoot, atRoot = true, treeExpanded = setOf(startRoot.path))
    return copy(tabs = saved + fresh, activeTab = saved.size).showing(fresh)
}

/** Switches to tab [index]; the others keep their view. */
internal fun BrowserState.selectTab(index: Int): BrowserState {
    val all = tabViews
    if (index !in all.indices || index == activeTab) return this
    return copy(tabs = all, activeTab = index).showing(all[index])
}

/** Closes tab [index]: the one before it (or the first) becomes active when it was the active one. Leaves one tab at least. */
internal fun BrowserState.closeTab(index: Int): BrowserState {
    val all = tabViews
    if (all.size < 2 || index !in all.indices) return this
    val remaining = all.filterIndexed { i, _ -> i != index }
    val next = when {
        index < activeTab -> activeTab - 1
        index == activeTab -> (index - 1).coerceAtLeast(0)
        else -> activeTab
    }
    val state = copy(tabs = remaining, activeTab = next)
    return if (index == activeTab) state.showing(remaining[next]) else state
}
