package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.HomeSection
import com.sonson.zettaiexplorer.domain.dragTarget
import com.sonson.zettaiexplorer.domain.movedTo
import com.sonson.zettaiexplorer.ui.browser.glyph
import com.sonson.zettaiexplorer.ui.browser.label
import com.sonson.zettaiexplorer.ui.browser.tint
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** The height of a row of the list: fixed, so the drag can turn a distance into a number of places. */
private val RowHeight = 56.dp

/**
 * The entries of the home page, section by section, each with a handle to drag it up or down inside its section and a switch to show or
 * hide it. A screen reader gets "move up" and "move down" on each row instead of the drag. The mounted volumes are not here: they are always
 * shown under Storage.
 */
@Composable
internal fun HomeSettingsSection(layout: HomeLayout, onMove: (HomeEntry, Int) -> Unit, onShown: (HomeEntry, Boolean) -> Unit) {
    Column {
        HomeSection.entries.forEach { section ->
            Text(
                stringResource(section.title()),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            )
            ReorderableEntries(layout.entries(section), layout.hidden, onMove, onShown)
        }
    }
}

@Composable
private fun ReorderableEntries(
    entries: List<HomeEntry>,
    hidden: Set<HomeEntry>,
    onMove: (HomeEntry, Int) -> Unit,
    onShown: (HomeEntry, Boolean) -> Unit,
) {
    // The rows keep a fixed height (the drag turns a distance into a number of places), taller as the font grows so a name is never cut.
    val rowHeight = RowHeight * LocalDensity.current.fontScale.coerceAtLeast(1f)
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    // The order as shown: it follows the stored one, but a drop applies at once instead of waiting for the file to be written.
    var shown by remember(entries) { mutableStateOf(entries) }
    var dragging by remember { mutableStateOf<HomeEntry?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    Column {
        shown.forEachIndexed { index, entry ->
            val start = dragging?.let(shown::indexOf) ?: -1
            val target = if (start >= 0) dragTarget(start, offset, rowPx, shown.size) else -1
            // The dragged row follows the finger; the rows it passes make room by one place.
            val slide = when {
                start < 0 || entry == dragging -> 0f
                index in (start + 1)..target -> -rowPx
                index in target until start -> rowPx
                else -> 0f
            }
            val animatedSlide by animateFloatAsState(slide, label = "home-row-slide")
            HomeEntryRow(
                entry = entry,
                rowHeight = rowHeight,
                visible = entry !in hidden,
                modifier = Modifier
                    .zIndex(if (entry == dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (entry == dragging) offset else animatedSlide },
                canMoveUp = index > 0,
                canMoveDown = index < shown.lastIndex,
                onShown = { onShown(entry, it) },
                onMoveBy = { by ->
                    val to = (index + by).coerceIn(0, shown.lastIndex)
                    shown = shown.movedTo(index, to)
                    onMove(entry, to)
                },
                onDragStart = {
                    dragging = entry
                    offset = 0f
                },
                onDrag = { delta ->
                    val from = shown.indexOf(entry)
                    // The row stays inside its section.
                    offset = (offset + delta).coerceIn(-from * rowPx, (shown.lastIndex - from) * rowPx)
                },
                onDragEnd = {
                    val from = shown.indexOf(entry)
                    val to = dragTarget(from, offset, rowPx, shown.size)
                    dragging = null
                    offset = 0f
                    if (to != from) {
                        shown = shown.movedTo(from, to)
                        onMove(entry, to)
                    }
                },
                onDragCancel = {
                    dragging = null
                    offset = 0f
                },
            )
        }
    }
}

@Composable
private fun HomeEntryRow(
    entry: HomeEntry,
    rowHeight: Dp,
    visible: Boolean,
    modifier: Modifier,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onShown: (Boolean) -> Unit,
    onMoveBy: (Int) -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val up = stringResource(R.string.settings_home_move_up)
    val down = stringResource(R.string.settings_home_move_down)
    Row(
        modifier
            .fillMaxWidth()
            .height(rowHeight)
            .semantics {
                customActions = buildList {
                    if (canMoveUp) add(CustomAccessibilityAction(up) { onMoveBy(-1); true })
                    if (canMoveDown) add(CustomAccessibilityAction(down) { onMoveBy(1); true })
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The handle is the only part that drags; it is 48 dp wide for the finger.
        Box(
            Modifier
                .width(56.dp)
                .height(rowHeight)
                .pointerInput(entry) {
                    detectDragGestures(
                        onDragStart = { onDragStart() },
                        onDrag = { change, amount ->
                            change.consume()
                            onDrag(amount.y)
                        },
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragCancel,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyphs.Grip, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        }
        Row(
            Modifier.weight(1f).height(rowHeight).toggleable(value = visible, role = Role.Switch, onValueChange = onShown).padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(entry.glyph(), contentDescription = null, tint = entry.tint(), modifier = Modifier.size(24.dp))
            Text(stringResource(entry.label()), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Switch(checked = visible, onCheckedChange = null)
        }
    }
}

private fun HomeSection.title(): Int = when (this) {
    HomeSection.Libraries -> R.string.home_libraries
    HomeSection.FileTypes -> R.string.home_file_types
    HomeSection.Storage -> R.string.home_storage
}
