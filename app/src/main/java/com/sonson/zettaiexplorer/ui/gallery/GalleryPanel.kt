package com.sonson.zettaiexplorer.ui.gallery

import com.sonson.zettaiexplorer.ui.library.rememberTagFoldState
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.LibraryPanel
import com.sonson.zettaiexplorer.ui.library.PanelChip
import com.sonson.zettaiexplorer.ui.library.panelChips
import com.sonson.zettaiexplorer.ui.library.panelChoice
import com.sonson.zettaiexplorer.ui.library.panelHeading
import com.sonson.zettaiexplorer.ui.library.panelSwitch
import com.sonson.zettaiexplorer.ui.library.panelView
import com.sonson.zettaiexplorer.ui.library.tagFilterChips
import com.sonson.zettaiexplorer.ui.theme.Glyphs

private fun GalleryView.icon(): ImageVector = when (this) {
    GalleryView.Timeline -> Glyphs.Clock
    GalleryView.Folders -> Glyphs.Folder
    GalleryView.Collections -> Glyphs.Stack
}

private fun GalleryLayout.icon(): ImageVector = when (this) {
    GalleryLayout.Grid -> Glyphs.Gallery
    GalleryLayout.Mosaic -> Glyphs.Mosaic
    GalleryLayout.Masonry -> Glyphs.Masonry
    GalleryLayout.Column -> Glyphs.SingleColumn
}

/** The Gallery's panel: its three views, what narrows them and how pictures are laid out. */
@Composable
fun GalleryPanel(viewModel: GalleryViewModel, links: LibraryLinks, close: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fold = rememberTagFoldState()
    val usage = remember(state.tags) { state.tags.values.flatten().groupingBy { it }.eachCount() }
    LibraryPanel(HomeEntry.Gallery, links) {
        GalleryView.entries.forEach { view ->
            panelView("view:${view.name}", view.label(), view.icon(), state.view == view) {
                viewModel.setView(view)
                close()
            }
        }
        if (state.vaultOpen) panelSwitch("vault-only", R.string.library_vault_only, Glyphs.Padlock, state.vaultOnly, viewModel::setVaultOnly)
        panelHeading("filter-heading", R.string.library_filter)
        panelChoice("filter", GalleryFilter.entries, state.filter, { it.label() }, onChoose = viewModel::setFilter)
        panelChips("favourites") {
            PanelChip(stringResource(R.string.shortcut_favourites), state.favouritesOnly, Glyphs.StarOutline, viewModel::toggleFavouritesOnly)
        }
        if (state.allTags.isNotEmpty()) panelHeading("tags-heading", R.string.tags_title)
        tagFilterChips(
            tags = state.allTags,
            chosen = { tag -> state.tagFilter?.let { sameTag(it, tag) } == true },
            fold = fold,
            onToggle = viewModel::toggleTagFilter,
            usage = { usage[it] ?: 0 },
        )
        panelHeading("layout-heading", R.string.gallery_layout_heading, state.layout.label())
        panelChoice("layout", GalleryLayout.entries, state.layout, { it.label() }, { it.icon() }, viewModel::setLayout)
        // The column shows one picture at full width: a size means nothing there.
        if (state.layout != GalleryLayout.Column) {
            panelHeading("density-heading", R.string.gallery_density_heading)
            panelChoice("density", GalleryDensity.entries, state.density, { it.label() }, onChoose = viewModel::setDensity)
        }
    }
}
