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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.GalleryFolder
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File

/** The folders that hold media as albums: the newest picture as cover, the name, and the parent folder and the count under it. */
@Composable
internal fun FolderGrid(folders: List<GalleryFolder>, bottomInset: Dp, onOpen: (String) -> Unit) {
    val style = LocalUiStyle.current
    LazyVerticalGrid(
        columns = GridCells.Adaptive(style.gridCellMinSize + 40.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = style.gridSpacing * 2, end = style.gridSpacing * 2, top = 8.dp, bottom = bottomInset + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(style.gridSpacing * 2),
        verticalArrangement = Arrangement.spacedBy(style.gridSpacing * 3),
    ) {
        items(folders, key = { it.path }) { folder -> FolderCard(folder, onClick = { onOpen(folder.path) }) }
    }
}

@Composable
private fun FolderCard(folder: GalleryFolder, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(style.badgeCorner))
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            AsyncImage(
                model = File(folder.cover.path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        val count = pluralStringResource(R.plurals.gallery_items, folder.count, folder.count)
        Text(
            text = if (folder.parentName.isEmpty()) count else "${folder.parentName} · $count",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
