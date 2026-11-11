package com.sonson.zettaiexplorer.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.CollectionSummary
import com.sonson.zettaiexplorer.ui.settings.PickerTexts
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File

/** What the collections part of the Gallery can ask for; a bundle so the stateless content stays previewable. */
data class CollectionActions(
    val onToggleFolder: (String) -> Unit = {},
    val onClearFolders: () -> Unit = {},
    val onAddToCollection: () -> Unit = {},
    val onPickCollection: (Long) -> Unit = {},
    val onCreateWithSelection: (String) -> Unit = {},
    val onNewCollection: () -> Unit = {},
    val onCreateEmpty: (String) -> Unit = {},
    val onOpenCollection: (Long) -> Unit = {},
    val onCloseCollection: () -> Unit = {},
    val onManage: (Long) -> Unit = {},
    val onRename: (Long, String) -> Unit = { _, _ -> },
    val onRemoveFolder: (Long, String) -> Unit = { _, _ -> },
    val onRequestDelete: (Long) -> Unit = {},
    val onConfirmDelete: (Long) -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onPickFolder: () -> Unit = {},
    val onPickerOpen: (File) -> Unit = {},
    val onPickerToggle: () -> Unit = {},
    val onPickerClose: () -> Unit = {},
    val onPickerCreateFolder: (String) -> Unit = {},
    val onPickerCreateEdited: () -> Unit = {},
)

// A move or a copy marks nothing and has no "remove" (the strings are the collection's, never shown).
internal val MovePickerTexts = PickerTexts(R.string.transfer_move_title, R.string.collections_picker_mark, R.string.transfer_move_here, R.string.collections_picker_remove, named = true)
internal val CopyPickerTexts = PickerTexts(R.string.transfer_copy_title, R.string.collections_picker_mark, R.string.transfer_copy_here, R.string.collections_picker_remove, named = true)

internal val CollectionPickerTexts = PickerTexts(
    R.string.collections_picker_title,
    R.string.collections_picker_mark,
    R.string.collections_picker_add,
    R.string.collections_picker_remove,
)

/** The collections as cards (cover, name, folders and items), under a button that makes a new one. */
@Composable
internal fun CollectionGrid(summaries: List<CollectionSummary>, bottomInset: Dp, actions: CollectionActions) {
    val style = LocalUiStyle.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize + 40.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, top = 8.dp, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing * 2),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing * 3),
    ) {
        item(key = "new", span = { GridItemSpan(maxLineSpan) }) {
            SecondaryButton(onClick = actions.onNewCollection, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.collections_new))
            }
        }
        if (summaries.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.collections_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(summaries, key = { it.collection.id }) { summary -> CollectionCard(summary, onClick = { actions.onOpenCollection(summary.collection.id) }) }
    }
}

@Composable
private fun CollectionCard(summary: CollectionSummary, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(style.badgeCorner))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val cover = summary.cover
            if (cover != null) {
                AsyncImage(model = File(cover.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Glyphs.Gallery, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(48.dp))
            }
        }
        Text(
            text = summary.collection.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        val folders = pluralStringResource(R.plurals.collections_folders, summary.collection.folders.size, summary.collection.folders.size)
        val items = pluralStringResource(R.plurals.gallery_items, summary.itemCount, summary.itemCount)
        Text(
            text = "$folders · $items",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
