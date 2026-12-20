package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.DangerButton
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.QuietButton

/**
 * Every page of the comic as a thumbnail, to go to one quickly: the grid opens on the page being read (marked), a tap opens that
 * page. Drawn over the reader, which stays where it is underneath.
 */
@Composable
internal fun ComicPagesGrid(
    viewModel: ComicViewModel,
    pageCount: Int,
    current: Int,
    onOpen: (Int) -> Unit,
    onClose: () -> Unit,
    /** Null when the comic cannot be changed (a copy in the cache): then nothing can be picked. */
    onRemove: ((Set<Int>) -> Unit)? = null,
) {
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = current)
    // Kept across a rotation, as the layer itself is.
    var picked by rememberSaveable(stateSaver = PickedSaver) { mutableStateOf(emptySet<Int>()) }
    var asking by rememberSaveable { mutableStateOf(false) }
    val picking = picked.isNotEmpty()
    // Registered after the reader's own: it is the first to see Back.
    BackHandler(enabled = picking) { picked = emptySet() }
    fun toggle(index: Int) {
        picked = if (index in picked) picked - index else picked + index
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            // The reader is still under this layer: a tap in a gap must not reach it.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (picking) {
                IconButton(onClick = { picked = emptySet() }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                }
                Text(
                    pluralStringResource(R.plurals.selected_count, picked.size, picked.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                QuietButton(onClick = { picked = (0 until pageCount).toSet() }) { Text(stringResource(R.string.action_select_all)) }
                // A comic keeps at least one page.
                IconButton(onClick = { asking = true }, enabled = picked.size < pageCount) {
                    Icon(
                        Glyphs.Trash,
                        contentDescription = stringResource(R.string.comic_pages_remove),
                        tint = if (picked.size < pageCount) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                }
                Text(stringResource(R.string.comic_pages_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.pdf_position, current + 1, pageCount),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(end = 12.dp),
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(CellMinWidth),
            state = state,
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f).navigationBarsPadding(),
        ) {
            items(count = pageCount, key = { it }) { index ->
                Thumbnail(
                    viewModel,
                    index,
                    current = index == current,
                    picked = index in picked,
                    onClick = { if (picking) toggle(index) else onOpen(index) },
                    onLongClick = if (onRemove != null) ({ toggle(index) }) else null,
                )
            }
        }
    }
    if (asking && onRemove != null) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(pluralStringResource(R.plurals.comic_pages_remove_title, picked.size, picked.size)) },
            text = { Text(stringResource(if (viewModel.removalIsFinal) R.string.comic_pages_remove_body_vault else R.string.comic_pages_remove_body)) },
            confirmButton = {
                DangerButton(onClick = {
                    asking = false
                    onRemove(picked)
                }) { Text(stringResource(R.string.comic_pages_remove_confirm)) }
            },
            dismissButton = { QuietButton(onClick = { asking = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Thumbnail(
    viewModel: ComicViewModel,
    index: Int,
    current: Boolean,
    picked: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val selected = current
    val bitmap by produceState<Bitmap?>(null, viewModel, index) { value = viewModel.thumbnail(index) }
    val description = stringResource(R.string.pdf_page_description, index + 1)
    val pickLabel = stringResource(R.string.action_pick)
    val shape = MaterialTheme.shapes.extraSmall
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(CellAspect)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (selected || picked) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClickLabel = if (onLongClick != null) pickLabel else null,
                onLongClick = onLongClick,
            )
            // A page ticked for removal, or the one on screen, is said as selected and not only drawn with a frame.
            .semantics {
                contentDescription = description
                this.selected = picked || selected
            },
    ) {
        val shown = bitmap
        if (shown != null) {
            Image(shown.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            CircularProgressIndicator(Modifier.size(20.dp).align(Alignment.Center), strokeWidth = 2.dp)
        }
        if (picked) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)))
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(24.dp)
                    .background(MaterialTheme.colorScheme.primary, shape),
            )
        }
        // The number sits on a plain chip so it reads over any picture.
        Text(
            text = (index + 1).toString(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, shape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

private val PickedSaver = listSaver<Set<Int>, Int>(save = { it.toList() }, restore = { it.toSet() })

private val CellMinWidth = 104.dp

/** A usual page's shape; a page of another shape is fitted inside the cell, not cropped. */
private const val CellAspect = 0.7f
