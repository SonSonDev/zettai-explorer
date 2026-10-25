package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.GalleryDensity
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.ui.theme.Glyphs

// The Gallery's controls above the pictures: the layout menu, the Timeline | Folders | Collections selector and the filter chips.
/** The layout and the size of the pictures, in a menu: the choices apply to every timeline (all media, a folder, a collection). */
@Composable
internal fun LayoutMenu(state: GalleryState, actions: GalleryActions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Glyphs.Layout, contentDescription = stringResource(R.string.gallery_layout_menu))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        MenuHeading(R.string.gallery_layout_heading)
        GalleryLayout.entries.forEach { layout ->
            ChoiceItem(stringResource(layout.label()), layout == state.layout) {
                actions.onLayout(layout)
                open = false
            }
        }
        HorizontalDivider()
        MenuHeading(R.string.gallery_density_heading)
        GalleryDensity.entries.forEach { density ->
            ChoiceItem(stringResource(density.label()), density == state.density, enabled = state.layout != GalleryLayout.Column) {
                actions.onDensity(density)
                open = false
            }
        }
    }
}

@Composable
private fun MenuHeading(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun ChoiceItem(label: String, chosen: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        enabled = enabled,
        trailingIcon = { if (chosen) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
    )
}

private fun GalleryLayout.label(): Int = when (this) {
    GalleryLayout.Grid -> R.string.gallery_layout_grid
    GalleryLayout.Mosaic -> R.string.gallery_layout_mosaic
    GalleryLayout.Masonry -> R.string.gallery_layout_masonry
    GalleryLayout.Column -> R.string.gallery_layout_column
}

private fun GalleryDensity.label(): Int = when (this) {
    GalleryDensity.Dense -> R.string.gallery_density_dense
    GalleryDensity.Normal -> R.string.gallery_density_normal
    GalleryDensity.Roomy -> R.string.gallery_density_roomy
}

/** Timeline, Folders or Collections: the ways to look at the same media. */
@Composable
internal fun ViewSelector(selected: GalleryView, onSelect: (GalleryView) -> Unit) {
    val views = GalleryView.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        views.forEachIndexed { index, view ->
            SegmentedButton(
                selected = view == selected,
                onClick = { onSelect(view) },
                shape = SegmentedButtonDefaults.itemShape(index, views.size),
            ) {
                Text(
                    stringResource(
                        when (view) {
                            GalleryView.Timeline -> R.string.gallery_view_timeline
                            GalleryView.Folders -> R.string.gallery_view_folders
                            GalleryView.Collections -> R.string.gallery_view_collections
                        },
                    ),
                )
            }
        }
    }
}

/** The kind of media, then "favourites only", then one chip per tag in use; all scroll sideways when they do not fit. */
@Composable
internal fun FilterRow(state: GalleryState, actions: GalleryActions) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GalleryFilter.entries.forEach { filter ->
            FilterChip(selected = filter == state.filter, onClick = { actions.onFilter(filter) }, label = { Text(stringResource(filter.label())) })
        }
        FilterChip(
            selected = state.favouritesOnly,
            onClick = actions.onFavouritesOnly,
            label = { Text(stringResource(R.string.shortcut_favourites)) },
            leadingIcon = { Icon(Glyphs.StarOutline, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        state.allTags.forEach { tag ->
            FilterChip(
                selected = state.tagFilter?.let { sameTag(it, tag) } == true,
                onClick = { actions.onTagFilter(tag) },
                label = { Text("#$tag") },
            )
        }
    }
}

private fun GalleryFilter.label(): Int = when (this) {
    GalleryFilter.All -> R.string.gallery_filter_all
    GalleryFilter.Photos -> R.string.gallery_filter_photos
    GalleryFilter.Videos -> R.string.gallery_filter_videos
}
