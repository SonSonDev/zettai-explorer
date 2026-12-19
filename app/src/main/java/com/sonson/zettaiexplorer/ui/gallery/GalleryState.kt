package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.ui.state.ToggleableState
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.domain.CollectionSummary
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.GalleryCollection
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryFolder
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.ui.settings.PickerState
import java.io.File

// What the Gallery shows, what one filtering pass produces, and the one-shot messages for the screen.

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
internal class Shown(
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
