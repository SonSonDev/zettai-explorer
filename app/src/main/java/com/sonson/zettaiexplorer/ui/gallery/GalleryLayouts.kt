package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryLayout
import com.sonson.zettaiexplorer.domain.mosaicRows
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The timeline in the layout the user chose: the same pictures, the same days, the same selection and stars, drawn four ways. */
@Composable
internal fun Timeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    when (state.layout) {
        GalleryLayout.Grid -> GridTimeline(state, bottomInset, actions)
        GalleryLayout.Mosaic -> MosaicTimeline(state, bottomInset, actions)
        GalleryLayout.Masonry -> MasonryTimeline(state, bottomInset, actions)
        GalleryLayout.Column -> ColumnTimeline(state, bottomInset, actions)
    }
}

/** Square cells, as many columns as fit the density's minimum width. */
@Composable
private fun GridTimeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    val style = LocalUiStyle.current
    val listState = rememberLazyGridState()
    val sizes = remember(state.groups) { state.groups.map { 1 + it.entries.size } }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = listState,
            columns = GridCells.Adaptive(state.density.cellMinDp(style.gridCellMinSize.value).dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = bottomInset + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
            verticalArrangement = Arrangement.spacedBy(style.gridSpacing),
        ) {
            state.groups.forEach { group ->
                item(key = "day-${group.day.toEpochDay()}", span = { GridItemSpan(maxLineSpan) }) { DayHeader(group.day) }
                items(group.entries, key = { it.path }) { entry -> Cell(entry, state, actions, Modifier.fillMaxWidth().aspectRatio(1f)) }
            }
        }
        DateScroller(listState.bridge(), { monthLabelAt(state.groups, sizes, it) }, Modifier.align(Alignment.TopEnd))
    }
}

/** Rows of equal height, each picture at its own shape, every row as wide as the screen. */
@Composable
private fun MosaicTimeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    val style = LocalUiStyle.current
    val padding = style.gridSpacing * 2
    val spacing = style.gridSpacing
    val listState = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val contentWidth = maxWidth - padding * 2
        val rowsByDay = remember(state.groups, contentWidth, state.density, spacing) {
            state.groups.map { group ->
                group to mosaicRows(group.entries.map { it.aspectRatio }, contentWidth.value, state.density.rowHeightDp, spacing.value)
            }
        }
        val sizes = remember(rowsByDay) { rowsByDay.map { (_, rows) -> 1 + rows.size } }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = padding, end = padding, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            rowsByDay.forEach { (group, rows) ->
                item(key = "day-${group.day.toEpochDay()}") { DayHeader(group.day) }
                items(rows, key = { "row-${group.day.toEpochDay()}-${it.start}" }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        group.entries.subList(row.start, row.start + row.count).forEach { entry ->
                            Cell(entry, state, actions, Modifier.size((entry.aspectRatio * row.heightDp).dp, row.heightDp.dp))
                        }
                    }
                }
            }
        }
        DateScroller(listState.bridge(), { monthLabelAt(state.groups, sizes, it) }, Modifier.align(Alignment.TopEnd))
    }
}

/** Columns of equal width, each picture at its own height, so the columns end unevenly. */
@Composable
private fun MasonryTimeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    val style = LocalUiStyle.current
    val listState = rememberLazyStaggeredGridState()
    val sizes = remember(state.groups) { state.groups.map { 1 + it.entries.size } }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            state = listState,
            columns = StaggeredGridCells.Adaptive(state.density.cellMinDp(style.gridCellMinSize.value).dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = bottomInset + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
            verticalItemSpacing = style.gridSpacing,
        ) {
            state.groups.forEach { group ->
                item(key = "day-${group.day.toEpochDay()}", span = StaggeredGridItemSpan.FullLine) { DayHeader(group.day) }
                items(group.entries, key = { it.path }) { entry -> Cell(entry, state, actions, Modifier.fillMaxWidth().aspectRatio(entry.aspectRatio)) }
            }
        }
        DateScroller(listState.bridge(), { monthLabelAt(state.groups, sizes, it) }, Modifier.align(Alignment.TopEnd))
    }
}

/** One picture at a time, as wide as the screen; tall portraits are cut a little so one never fills more than the screen. */
@Composable
private fun ColumnTimeline(state: GalleryState, bottomInset: Dp, actions: GalleryActions) {
    val style = LocalUiStyle.current
    val listState = rememberLazyListState()
    val sizes = remember(state.groups) { state.groups.map { 1 + it.entries.size } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = bottomInset + 16.dp),
            verticalArrangement = Arrangement.spacedBy(style.gridSpacing * 2),
        ) {
            state.groups.forEach { group ->
                item(key = "day-${group.day.toEpochDay()}") { DayHeader(group.day) }
                items(group.entries, key = { it.path }) { entry ->
                    Cell(entry, state, actions, Modifier.fillMaxWidth().aspectRatio(entry.aspectRatio.coerceAtLeast(MinColumnAspect)))
                }
            }
        }
        DateScroller(listState.bridge(), { monthLabelAt(state.groups, sizes, it) }, Modifier.align(Alignment.TopEnd))
    }
}

private const val MinColumnAspect = 0.6f

@Composable
private fun DayHeader(day: LocalDate) {
    val format = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    Text(
        text = day.format(format),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 2.dp).semantics { heading() },
    )
}

@Composable
private fun Cell(entry: FileEntry, state: GalleryState, actions: GalleryActions, modifier: Modifier) {
    GalleryCell(
        entry = entry,
        selected = entry.path in state.selection,
        starred = entry.path in state.favourites,
        modifier = modifier,
        onClick = { actions.onOpen(entry.path) },
        onLongClick = { actions.onToggleSelect(entry.path) },
    )
}

/** A thumbnail whose size the layout decides; a video carries a small play mark, a favourite a star, a selected one a check. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryCell(
    entry: FileEntry,
    selected: Boolean,
    starred: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val style = LocalUiStyle.current
    Box(
        modifier
            .clip(RoundedCornerShape(style.badgeCorner))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected },
    ) {
        AsyncImage(
            model = File(entry.path),
            contentDescription = entry.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (entry.type == FileType.Video) {
            // On a disc of the surface colour so the mark reads over any picture.
            Box(
                Modifier.align(Alignment.BottomStart).padding(4.dp).size(22.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Glyphs.Video, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
            }
        }
        if (selected) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
        if (starred) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = stringResource(R.string.action_favourite),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
