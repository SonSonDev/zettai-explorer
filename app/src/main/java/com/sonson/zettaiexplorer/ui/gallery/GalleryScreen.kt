package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.DayGroup
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.GalleryFilter
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The Gallery's timeline: every photo, GIF and video, newest first, under one header per day. */
@Composable
fun GalleryScreen(viewModel: GalleryViewModel, onOpenMedia: (String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The media index and the disk change while the app is away: read again every time the screen opens.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    GalleryContent(state, onBack = onBack, onFilter = viewModel::setFilter, onOpen = onOpenMedia, onRetry = viewModel::refresh)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GalleryContent(
    state: GalleryState,
    onBack: () -> Unit,
    onFilter: (GalleryFilter) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.gallery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
    ) { inner ->
        Column(Modifier.fillMaxSize().padding(top = inner.calculateTopPadding())) {
            FilterRow(state.filter, onFilter)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.failed -> Message(R.string.gallery_error, Glyphs.FolderOff, R.string.action_retry, onRetry)
                    state.groups.isEmpty() -> Message(R.string.gallery_empty, Glyphs.Gallery, null, onRetry)
                    else -> Timeline(state.groups, inner.calculateBottomPadding(), onOpen)
                }
            }
        }
    }
}

@Composable
private fun FilterRow(selected: GalleryFilter, onSelect: (GalleryFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GalleryFilter.entries.forEach { filter ->
            FilterChip(selected = filter == selected, onClick = { onSelect(filter) }, label = { Text(stringResource(filter.label())) })
        }
    }
}

private fun GalleryFilter.label(): Int = when (this) {
    GalleryFilter.All -> R.string.gallery_filter_all
    GalleryFilter.Photos -> R.string.gallery_filter_photos
    GalleryFilter.Videos -> R.string.gallery_filter_videos
}

@Composable
private fun Timeline(groups: List<DayGroup>, bottomInset: Dp, onOpen: (String) -> Unit) {
    val style = LocalUiStyle.current
    val dayFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing),
    ) {
        groups.forEach { group ->
            item(key = "day-${group.day.toEpochDay()}", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = group.day.format(dayFormat),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 2.dp).semantics { heading() },
                )
            }
            items(group.entries, key = { it.path }) { entry -> GalleryCell(entry, onClick = { onOpen(entry.path) }) }
        }
    }
}

/** A square thumbnail; a video carries a small play mark. The file name is the description read aloud. */
@Composable
private fun GalleryCell(entry: FileEntry, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(style.badgeCorner))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClick = onClick),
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
    }
}

@Composable
private fun Message(text: Int, icon: ImageVector, actionLabel: Int?, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(48.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null) TextButton(onClick = onAction) { Text(stringResource(actionLabel)) }
    }
}
