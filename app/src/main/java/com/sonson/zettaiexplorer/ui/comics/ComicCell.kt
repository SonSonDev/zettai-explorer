package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.comic.ComicCover
import com.sonson.zettaiexplorer.domain.ComicProgress
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** A usual comic page, the shape of every cell. */
internal const val CoverAspect = 0.7f

/** A cover and its title; a line at the bottom of the cover says how far an open comic was read (nothing once it is finished). */
@Composable
internal fun Cell(
    comic: IndexedComic,
    progress: ComicProgress?,
    picked: Boolean,
    /** A selection is going on: the covers that are not picked step back, so the picked ones stand out. */
    selecting: Boolean,
    modifier: Modifier,
    onClick: (String) -> Unit,
    onLongClick: (String) -> Unit,
) {
    val readState = when {
        progress == null -> stringResource(R.string.comic_unread)
        progress.finished -> stringResource(R.string.comic_read)
        else -> stringResource(R.string.comic_in_progress, progress.page + 1, progress.pageCount)
    }
    val pickLabel = stringResource(R.string.action_pick)
    Column(
        modifier
            .combinedClickable(role = Role.Button, onLongClickLabel = pickLabel, onLongClick = { onLongClick(comic.path) }) { onClick(comic.path) }
            .semantics {
                stateDescription = readState
                selected = picked
            },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(CoverAspect).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                // Drawn over the cover: a thick frame says "picked" without relying on colour alone (the others are dimmed too).
                .then(if (picked) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            // The icon stays under the cover while it loads, and alone when there is none.
            Icon(Glyphs.Book, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            AsyncImage(
                model = ComicCover(comic.path, comic.modifiedMillis, comic.sizeBytes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (picked) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)))
            } else if (selecting) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
            }
            if (progress != null && !progress.finished) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.surface)) {
                    Box(Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Text(
            comic.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp).alpha(if (selecting && !picked) 0.5f else 1f),
        )
    }
}
