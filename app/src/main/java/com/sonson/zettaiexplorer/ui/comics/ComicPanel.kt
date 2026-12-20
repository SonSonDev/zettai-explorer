package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.ui.library.rememberTagFoldState
import com.sonson.zettaiexplorer.domain.tagNamespace
import com.sonson.zettaiexplorer.ui.library.PanelChip
import com.sonson.zettaiexplorer.ui.library.panelChips
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.vector.ImageVector
import com.sonson.zettaiexplorer.ui.library.panelChoice
import com.sonson.zettaiexplorer.ui.library.panelSwitch
import com.sonson.zettaiexplorer.ui.library.panelView
import com.sonson.zettaiexplorer.ui.library.tagFilterChips
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.ComicStatus
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.LibraryPanel
import com.sonson.zettaiexplorer.ui.library.panelHeading

internal fun ComicStatus.label(): Int = when (this) {
    ComicStatus.All -> R.string.comic_all
    ComicStatus.InProgress -> R.string.comic_status_in_progress
    ComicStatus.Unread -> R.string.comic_status_unread
    ComicStatus.Read -> R.string.comic_status_read
}

private fun ComicStatus.icon(): ImageVector = when (this) {
    ComicStatus.All -> Glyphs.Book
    ComicStatus.InProgress -> Glyphs.Bookmark
    ComicStatus.Unread -> Glyphs.Unread
    ComicStatus.Read -> Icons.Default.Check
}

private fun ComicSort.label(): Int = if (this == ComicSort.Name) R.string.sort_name else R.string.sort_modified

/** The comics' panel: by reading state, by tag, and the order. */
@Composable
fun ComicPanel(viewModel: ComicLibraryViewModel, links: LibraryLinks, close: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val content = state as? ComicLibraryState.Content
    val fold = rememberTagFoldState()
    val counts = content?.libraryTags.orEmpty()
    LibraryPanel(HomeEntry.Comics, links) {
        ComicStatus.entries.forEach { status ->
            panelView("status:${status.name}", status.label(), status.icon(), content?.status == status && content.view == ComicView.Flat) {
                viewModel.setStatus(status)
                close()
            }
            // The collections come right after "All comics": the same wall, read through the collections.
            if (status == ComicStatus.All) {
                panelView("view:collections", R.string.comic_view_collections, Glyphs.Stack, content?.view == ComicView.Collections && content.status == ComicStatus.All) {
                    viewModel.showCollections()
                    close()
                }
                // Nothing to list once every comic is in a collection (or when there are no collections: it would be "All comics" again);
                // it stays while it is the view on screen, so the panel does not lose the highlight under the user's feet.
                val active = content?.view == ComicView.Uncollected && content.status == ComicStatus.All
                if (active || (content != null && content.collections.isNotEmpty() && content.uncollectedCount > 0)) {
                    panelView("view:uncollected", R.string.comic_view_uncollected, Glyphs.Book, active) {
                        viewModel.showUncollected()
                        close()
                    }
                }
            }
        }
        if (content?.vaultOpen == true) {
            panelSwitch("vault-only", R.string.library_vault_only, Glyphs.Padlock, content.vaultOnly, viewModel::setVaultOnly)
        }
        if (counts.isNotEmpty()) panelHeading("tags-heading", R.string.tags_title)
        tagFilterChips(
            tags = counts.keys.sortedBy { it.lowercase() },
            chosen = { it in content?.filter.orEmpty() },
            fold = fold,
            onToggle = viewModel::toggleFilter,
            count = { counts[it]?.toString() },
            usage = { counts[it] ?: 0 },
            without = { namespace -> content?.all.orEmpty().count { comic -> content?.tags?.get(comic.path).orEmpty().none { tagNamespace(it) == namespace } } },
        )
        panelHeading("display-heading", R.string.comic_display)
        panelChips("short-titles") {
            val short = content?.shortTitles == true
            PanelChip(stringResource(R.string.comic_short_titles), short) { viewModel.setShortTitles(!short) }
        }
        // What is in progress is always listed the last read first.
        if (content?.status != ComicStatus.InProgress) {
            panelHeading("sort-heading", R.string.library_sort)
            panelChoice("sort", ComicSort.entries, content?.sort, { it.label() }, onChoose = viewModel::setSort)
        }
    }
}
