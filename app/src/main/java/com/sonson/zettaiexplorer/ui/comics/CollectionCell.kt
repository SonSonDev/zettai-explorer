package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.comic.ComicCover
import com.sonson.zettaiexplorer.domain.ComicCollection
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** A collection on the wall (a tap opens it, a long press offers rename, move and delete): the cover of its first comic in a frame (a stack icon says it holds more), its name and how many comics lie under it. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CollectionCell(collection: ComicCollection, cover: IndexedComic?, count: Int, modifier: Modifier, onLongClick: () -> Unit, onClick: () -> Unit) {
    val optionsLabel = stringResource(R.string.action_options)
    Column(modifier.combinedClickable(role = Role.Button, onLongClickLabel = optionsLabel, onLongClick = onLongClick, onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(CoverAspect).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(2.dp, MaterialTheme.colorScheme.outline),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyphs.Stack, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            if (cover != null) {
                AsyncImage(
                    model = ComicCover(cover.path, cover.modifiedMillis, cover.sizeBytes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Icon(
                Glyphs.Stack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)).padding(2.dp).size(18.dp),
            )
        }
        Text(collection.name, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        Text(
            pluralStringResource(R.plurals.collection_comic_count, count, count),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
