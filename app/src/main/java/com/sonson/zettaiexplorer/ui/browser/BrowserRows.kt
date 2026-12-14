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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.theme.BadgeLook
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.glyph
import com.sonson.zettaiexplorer.ui.theme.styledRow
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
    favourites: Set<String> = emptySet(),
    reveal: String? = null,
    onRevealed: () -> Unit = {},
) {
    val selecting = selection.isNotEmpty()
    val listState = rememberLazyListState()
    // Scrolls to the revealed item as soon as the listing holds it (it may still be loading).
    LaunchedEffect(reveal, entries) {
        val index = if (reveal == null) -1 else entries.indexOfFirst { it.path == reveal }
        if (index >= 0) {
            listState.scrollToItem(index)
            onRevealed()
        }
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
        items(entries, key = { it.path }) { entry ->
            FileRow(
                entry = entry,
                selected = entry.path in selection,
                showFolder = showFolder,
                tags = tags[entry.path].orEmpty(),
                starred = entry.path in favourites,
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
    starred: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val style = LocalUiStyle.current
    val context = LocalContext.current
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.modifiedMillis))
    val details = if (entry.missing) stringResource(R.string.favourite_missing) else if (entry.isDirectory) date else Formatter.formatFileSize(context, entry.sizeBytes) + " · " + date
    // In a type view the files come from many folders: say which one.
    val withFolder = if (showFolder) details + " · " + File(entry.path).parentFile?.name.orEmpty() else details
    val accent = MaterialTheme.colorScheme.primary
    val subtitle = buildAnnotatedString {
        append(withFolder)
        if (tags.isNotEmpty()) {
            append(" · ")
            withStyle(SpanStyle(color = accent)) { append(tags.joinToString(" ") { "#$it" }) }
        }
    }
    Row(
        modifier = Modifier
            .alpha(if (entry.missing) MissingAlpha else 1f)
            .styledRow(selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TypeBadge(entry, selected)
        Column(Modifier.weight(1f)) {
            // Folders in a heavier weight: they are the first thing to tell apart from the files.
            Text(
                entry.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (entry.isDirectory) FontWeight.Medium else null,
            )
            Text(
                subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (starred) {
            Icon(
                Icons.Default.Star,
                contentDescription = stringResource(R.string.action_favourite),
                tint = accent,
                modifier = Modifier.size(16.dp),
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
 * The Ma look of [TypeBadge]: no tile. Every kind of file is a thin line drawing in its own soft colour; an image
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
                // The icon shows while the thumbnail loads, and stays if it cannot be made (a damaged or unsupported file).
                Icon(entry.type.glyph(), contentDescription = null, tint = LocalTypeTints.current.of(entry.type))
                AsyncImage(model = File(entry.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (selected) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            selected -> Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            else -> Icon(entry.type.glyph(), contentDescription = null, tint = LocalTypeTints.current.of(entry.type))
        }
    }
}

internal fun FileType.badgeLabel(): Int = when (this) {
    FileType.Folder -> R.string.badge_folder
    FileType.Image -> R.string.badge_image
    FileType.Gif -> R.string.badge_gif
    FileType.Video -> R.string.badge_video
    FileType.Audio -> R.string.badge_audio
    FileType.Pdf -> R.string.badge_pdf
    FileType.Apk -> R.string.badge_apk
    FileType.Html -> R.string.badge_html
    FileType.Markdown -> R.string.badge_markdown
    FileType.Text -> R.string.badge_text
    FileType.Archive -> R.string.badge_archive
    FileType.Comic -> R.string.badge_comic
    FileType.Other -> R.string.badge_other
}
