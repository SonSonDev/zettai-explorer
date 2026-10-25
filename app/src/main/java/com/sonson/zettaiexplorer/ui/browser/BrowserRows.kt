package com.sonson.zettaiexplorer.ui.browser

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.theme.BadgeLook
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Opacity of a favourite whose file is gone. */
internal const val MissingAlpha = 0.5f

@Composable
internal fun FileList(
    entries: List<FileEntry>,
    selection: Set<String>,
    actions: BrowserActions,
    showFolder: Boolean = false,
    tags: Map<String, List<String>> = emptyMap(),
) {
    val selecting = selection.isNotEmpty()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        items(entries, key = { it.path }) { entry ->
            FileRow(
                entry = entry,
                selected = entry.path in selection,
                showFolder = showFolder,
                tags = tags[entry.path].orEmpty(),
                // In selection mode a tap toggles; otherwise it opens. A long press always starts or extends a selection.
                onClick = { if (selecting) actions.onToggleSelect(entry.path) else actions.onOpen(entry) },
                onLongClick = { actions.onToggleSelect(entry.path) },
            )
        }
    }
}

@Composable
private fun FileRow(
    entry: FileEntry,
    selected: Boolean,
    showFolder: Boolean,
    tags: List<String>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val style = LocalUiStyle.current
    val context = LocalContext.current
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.modifiedMillis))
    val details = if (entry.missing) stringResource(R.string.favourite_missing) else if (entry.isDirectory) date else Formatter.formatFileSize(context, entry.sizeBytes) + " · " + date
    // In a type view the files come from many folders: say which one.
    val withFolder = if (showFolder) details + " · " + File(entry.path).parentFile?.name.orEmpty() else details
    val subtitle = if (tags.isEmpty()) withFolder else withFolder + " · " + tags.joinToString(" ") { "#$it" }
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (entry.missing) MissingAlpha else 1f)
            .heightIn(min = style.rowHeight) // grows with the text (a large font), never clips the details line
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .drawBehind {
                // The Ma style: a hairline under each row, and a thin accent bar on the left of a selected one.
                if (style.hairlines) drawLine(hairline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                if (selected && style.selectionBar) drawRect(accent, size = Size(2.dp.toPx(), size.height))
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TypeBadge(entry, selected)
        Column(Modifier.weight(1f)) {
            Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Type label with, for images, GIFs and videos, a thumbnail drawn over it: the label stays visible while the
 * thumbnail loads or if it fails. A selected row shows a check mark instead. Decorative: the name says it all.
 */
@Composable
internal fun TypeBadge(entry: FileEntry, selected: Boolean) {
    val style = LocalUiStyle.current
    if (style.badgeLook == BadgeLook.Caps) {
        CapsBadge(entry, selected)
        return
    }
    Box(
        modifier = Modifier
            .size(style.badgeSize)
            .clip(RoundedCornerShape(style.badgeCorner))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(entry.type.badgeLabel()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (entry.type == FileType.Image || entry.type == FileType.Gif || entry.type == FileType.Video) {
            AsyncImage(
                model = File(entry.path),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

/**
 * The Ma look of [TypeBadge]: no tile. A folder is a thin line drawing, other files their type in small spaced capitals; an image
 * or a video keeps a small thumbnail (with the label under it while it loads). A selected row shows a check in the accent colour.
 */
@Composable
private fun CapsBadge(entry: FileEntry, selected: Boolean) {
    val style = LocalUiStyle.current
    val media = entry.type == FileType.Image || entry.type == FileType.Gif || entry.type == FileType.Video
    Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) {
        when {
            media -> Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(style.badgeCorner)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(entry.type.badgeLabel()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AsyncImage(model = File(entry.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (selected) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            selected -> Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            entry.type == FileType.Folder -> Icon(FolderGlyph, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Text(
                text = stringResource(entry.type.badgeLabel()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

internal fun FileType.badgeLabel(): Int = when (this) {
    FileType.Folder -> R.string.badge_folder
    FileType.Image -> R.string.badge_image
    FileType.Gif -> R.string.badge_gif
    FileType.Video -> R.string.badge_video
    FileType.Pdf -> R.string.badge_pdf
    FileType.Apk -> R.string.badge_apk
    FileType.Other -> R.string.badge_other
}
