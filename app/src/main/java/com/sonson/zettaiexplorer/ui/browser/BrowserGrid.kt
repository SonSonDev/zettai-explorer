package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.theme.BadgeLook
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.glyph
import java.io.File

/** Thumbnail grid: as many columns as fit [com.sonson.zettaiexplorer.ui.theme.UiStyle.gridCellMinSize]. */
@Composable
internal fun FileGrid(entries: List<FileEntry>, selection: Set<String>, actions: BrowserActions) {
    val style = LocalUiStyle.current
    val selecting = selection.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing),
    ) {
        items(entries, key = { it.path }) { entry ->
            FileCell(
                entry = entry,
                selected = entry.path in selection,
                onClick = { if (selecting) actions.onToggleSelect(entry.path) else actions.onOpen(entry) },
                onLongClick = { actions.onToggleSelect(entry.path) },
            )
        }
    }
}

@Composable
private fun FileCell(entry: FileEntry, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val style = LocalUiStyle.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (entry.missing) MissingAlpha else 1f)
            .clip(RoundedCornerShape(style.badgeCorner))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .padding(style.gridSpacing),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(style.badgeCorner))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (style.badgeLook == BadgeLook.Caps) {
                Icon(entry.type.glyph(), contentDescription = null, tint = LocalTypeTints.current.of(entry.type), modifier = Modifier.size(style.badgeSize))
            } else {
                Text(
                    text = stringResource(entry.type.badgeLabel()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (entry.type == FileType.Image || entry.type == FileType.Gif || entry.type == FileType.Video) {
                AsyncImage(
                    model = File(entry.path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (selected) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        Text(
            text = entry.name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
        )
    }
}
