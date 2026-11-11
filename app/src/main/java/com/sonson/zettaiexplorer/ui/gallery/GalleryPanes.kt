package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.CollectionSummary
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.GalleryFolder
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File

private val PaneWidth = 300.dp

/**
 * On a wide screen the Folders and Collections views are two panes: the list on the left, the timeline of the one chosen on the
 * right. Choosing in the list does not leave the screen, so Back leaves the Gallery.
 */
@Composable
internal fun SideBySide(state: GalleryState, bottomInset: Dp, actions: GalleryActions, collectionActions: CollectionActions) {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.width(PaneWidth).fillMaxHeight()) {
            when (state.view) {
                GalleryView.Folders -> FolderList(state, bottomInset, actions, collectionActions)
                GalleryView.Collections -> CollectionList(state, bottomInset, collectionActions)
                GalleryView.Timeline -> Unit
            }
        }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxHeight()) {
            val chosen = if (state.view == GalleryView.Folders) state.folder != null else state.collection != null
            when {
                !chosen -> Message(
                    if (state.view == GalleryView.Folders) R.string.gallery_choose_folder else R.string.gallery_choose_collection,
                    Glyphs.Gallery,
                    null,
                    actions.onRetry,
                )
                state.groups.isEmpty() -> Message(
                    if (state.collection != null) R.string.collections_empty_inside else R.string.gallery_empty,
                    Glyphs.Gallery,
                    null,
                    actions.onRetry,
                )
                else -> Timeline(state, bottomInset, actions)
            }
        }
    }
}

/** The folders as compact rows; the one shown on the right is highlighted. A long press selects (to add to a collection). */
@Composable
private fun FolderList(state: GalleryState, bottomInset: Dp, actions: GalleryActions, collectionActions: CollectionActions) {
    if (state.folders.isEmpty()) {
        Message(R.string.gallery_empty, Glyphs.Gallery, null, actions.onRetry)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomInset + 16.dp)) {
        items(state.folders, key = { it.path }) { folder ->
            PaneRow(
                cover = folder.cover,
                title = folder.name,
                subtitle = folderSubtitle(folder),
                current = folder.path == state.folder,
                selected = folder.path in state.folderSelection,
                onClick = { if (state.selectingFolders) collectionActions.onToggleFolder(folder.path) else actions.onOpenFolder(folder.path) },
                onLongClick = { collectionActions.onToggleFolder(folder.path) },
            )
        }
    }
}

@Composable
private fun folderSubtitle(folder: GalleryFolder): String {
    val count = pluralStringResource(R.plurals.gallery_items, folder.count, folder.count)
    return if (folder.parentName.isEmpty()) count else "${folder.parentName} · $count"
}

/** The collections as compact rows, under the button that makes a new one. */
@Composable
private fun CollectionList(state: GalleryState, bottomInset: Dp, collectionActions: CollectionActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomInset + 16.dp)) {
        item(key = "new") {
            SecondaryButton(
                onClick = collectionActions.onNewCollection,
                modifier = Modifier.fillMaxWidth().padding(12.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.collections_new)) }
        }
        if (state.summaries.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.collections_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        items(state.summaries, key = { it.collection.id }) { summary ->
            PaneRow(
                cover = summary.cover,
                title = summary.collection.name,
                subtitle = collectionSubtitle(summary),
                current = summary.collection.id == state.collection,
                selected = false,
                onClick = { collectionActions.onOpenCollection(summary.collection.id) },
                onLongClick = {},
            )
        }
    }
}

@Composable
private fun collectionSubtitle(summary: CollectionSummary): String {
    val folders = pluralStringResource(R.plurals.collections_folders, summary.collection.folders.size, summary.collection.folders.size)
    val items = pluralStringResource(R.plurals.gallery_items, summary.itemCount, summary.itemCount)
    return "$folders · $items"
}

/** A row of a side list: a small cover, a name and a line under it. [current] is what the right pane shows. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PaneRow(
    cover: FileEntry?,
    title: String,
    subtitle: String,
    current: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val style = LocalUiStyle.current
    val highlight = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        current -> MaterialTheme.colorScheme.secondaryContainer
        else -> Color.Transparent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(highlight)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = current || selected }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(style.badgeCorner)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                AsyncImage(model = File(cover.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Glyphs.Gallery, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
