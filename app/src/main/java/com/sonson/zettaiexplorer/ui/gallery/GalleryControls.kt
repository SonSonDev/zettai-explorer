package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView

// What the panel chose to narrow the Gallery with, shown above the pictures, and the names of the panel's choices.
/** One chip per active filter; a tap lets it go. Nothing at all when everything is shown. */
@Composable
internal fun ActiveFilters(state: GalleryState, actions: GalleryActions) {
    if (state.filter == GalleryFilter.All && !state.favouritesOnly && state.tagFilter == null) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.filter != GalleryFilter.All) FilterInput(stringResource(state.filter.label())) { actions.onFilter(GalleryFilter.All) }
        if (state.favouritesOnly) FilterInput(stringResource(R.string.shortcut_favourites), actions.onFavouritesOnly)
        state.tagFilter?.let { tag -> FilterInput("#$tag") { actions.onTagFilter(tag) } }
    }
}

@Composable
private fun FilterInput(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.comic_filter_remove), modifier = Modifier.size(18.dp)) },
    )
}

internal fun GalleryView.label(): Int = when (this) {
    GalleryView.Timeline -> R.string.gallery_view_timeline
    GalleryView.Folders -> R.string.gallery_view_folders
    GalleryView.Collections -> R.string.gallery_view_collections
}

internal fun GalleryLayout.label(): Int = when (this) {
    GalleryLayout.Grid -> R.string.gallery_layout_grid
    GalleryLayout.Mosaic -> R.string.gallery_layout_mosaic
    GalleryLayout.Masonry -> R.string.gallery_layout_masonry
    GalleryLayout.Column -> R.string.gallery_layout_column
}

internal fun GalleryDensity.label(): Int = when (this) {
    GalleryDensity.Dense -> R.string.gallery_density_dense
    GalleryDensity.Normal -> R.string.gallery_density_normal
    GalleryDensity.Roomy -> R.string.gallery_density_roomy
}

internal fun GalleryFilter.label(): Int = when (this) {
    GalleryFilter.All -> R.string.gallery_filter_all
    GalleryFilter.Photos -> R.string.gallery_filter_photos
    GalleryFilter.Videos -> R.string.gallery_filter_videos
}
