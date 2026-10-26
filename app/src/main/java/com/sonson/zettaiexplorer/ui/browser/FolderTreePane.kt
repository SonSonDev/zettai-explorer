package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.treeRows
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.glyph
import java.io.File

/** Window width from which the explorer shows the folder tree next to the content (dp). */
const val TwoPaneMinWidthDp = 720

private val RowHeight = 48.dp
private val IndentStep = 16.dp

/**
 * Tablet left pane: the type shortcuts, then the folder tree. A tap on a folder name opens it in the content pane; a tap
 * on its chevron only opens or closes it. The folder being browsed is highlighted.
 */
@Composable
fun FolderTreePane(state: BrowserState, actions: BrowserActions, modifier: Modifier = Modifier) {
    val rows = remember(state.root, state.roots, state.treeChildren, state.treeExpanded) {
        treeRows(state.roots.ifEmpty { listOf(StorageRoot(state.root.path, null, true)) }, state.treeChildren, state.treeExpanded)
    }
    LazyColumn(modifier) {
        item(key = "gallery") {
            PaneRow(
                label = stringResource(R.string.shortcut_gallery),
                selected = false,
                icon = Glyphs.Gallery,
                onClick = actions.onOpenGallery,
            )
        }
        item(key = "music") {
            PaneRow(
                label = stringResource(R.string.shortcut_music),
                selected = false,
                icon = Glyphs.Audio,
                onClick = actions.onOpenMusic,
            )
        }
        item(key = "favourites") {
            PaneRow(
                label = stringResource(R.string.shortcut_favourites),
                selected = state.favouritesView,
                icon = Glyphs.StarOutline,
                onClick = actions.onOpenFavourites,
            )
        }
        items(TypeFilter.entries, key = { "type-${it.name}" }) { filter ->
            PaneRow(
                label = stringResource(filter.label()),
                selected = state.typeFilter == filter,
                icon = filter.fileType().glyph(),
                tint = LocalTypeTints.current.of(filter.fileType()),
                onClick = { actions.onOpenType(filter) },
            )
        }
        item(key = "downloads") {
            PaneRow(
                label = stringResource(R.string.shortcut_downloads),
                selected = false,
                icon = Glyphs.TrayDown,
                onClick = { actions.onNavigate(File(state.primaryDir, "Download")) },
            )
        }
        item(key = "divider") { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
        items(rows, key = { it.path }) { row ->
            val noChildren = row.loaded && state.treeChildren[row.path].orEmpty().isEmpty()
            TreeRowItem(
                label = row.name ?: stringResource(R.string.storage_root),
                depth = row.depth,
                expanded = row.expanded,
                showChevron = !noChildren,
                selected = !state.inTypeView && !state.favouritesView && state.dir.path == row.path,
                onOpen = { actions.onNavigate(File(row.path)) },
                onToggle = { actions.onToggleTree(row.path) },
            )
        }
    }
}

@Composable
internal fun PaneRow(label: String, selected: Boolean, icon: ImageVector? = null, tint: Color? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TreeRowItem(
    label: String,
    depth: Int,
    expanded: Boolean,
    showChevron: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowHeight)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 8.dp + IndentStep * depth, height = RowHeight)) // indentation
        Box(
            modifier = Modifier
                .size(RowHeight)
                .clickable(enabled = showChevron, role = Role.Button, onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            if (showChevron) {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(if (expanded) R.string.tree_collapse else R.string.tree_expand, label),
                )
            }
        }
        Icon(
            Glyphs.Folder,
            contentDescription = null,
            tint = LocalTypeTints.current.folder,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
                .heightIn(min = RowHeight)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(end = 8.dp, top = 12.dp, bottom = 12.dp),
        )
    }
}
