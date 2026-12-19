package com.sonson.zettaiexplorer.ui.browser

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeGridColumns
import com.sonson.zettaiexplorer.domain.homeRowSize
import com.sonson.zettaiexplorer.domain.HomeSection
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.formatCount
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.glyph
import java.io.File

/** What one tile of the grid opens: an entry of the layout, or a mounted volume (always listed under Storage). */
private sealed interface HomeTileItem {
    data class Entry(val entry: HomeEntry) : HomeTileItem
    data class Volume(val volume: StorageRoot) : HomeTileItem
}

/**
 * The home page: the entries in three titled sections (Libraries, File types, Storage), each tile a coloured badge, the count in large
 * figures, the name and one line of detail (the weight of what it holds, or the room left on a volume with a thin gauge). Which entries
 * show and in what order comes from [BrowserState.homeLayout]; the mounted volumes are always first under Storage, and Storage comes
 * first on the page. A tile with a count of zero is dimmed. A section with nothing
 * left to show is not drawn.
 */
@Composable
internal fun HomeContent(state: BrowserState, actions: BrowserActions, modifier: Modifier = Modifier) {
    val volumes = state.roots.ifEmpty { listOf(StorageRoot(state.root.path, null, true)) }
    // A bigger font makes the tiles wider (fewer across), so a name keeps its room: two across at a 200 % font on a phone.
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val context = LocalContext.current
    val tints = LocalTypeTints.current
    var typesOpen by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier) {
        // How many ordinary tiles fit across. The grid has two columns per tile, so the storage tiles can be one and a half tiles wide
        // (two across on a phone): their name ("Internal storage") then fits on one line and their gauge has room.
        val across = ((maxWidth - 32.dp + 12.dp) / (HomeTileMinWidth * (1f + (fontScale - 1f) * 0.6f) + 12.dp)).toInt().coerceAtLeast(1)
        // The storage tiles are wider than the others (two across on a phone) for their gauge and their name.
        val storageAcross = if (across >= 4) across - 1 else if (across == 3) 2 else across
        LazyVerticalGrid(
            columns = GridCells.Fixed(HomeGridColumns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The places come first: they are what a file manager is for; the libraries and the types follow.
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) { HomeSearchField(actions.onSearchHome) }
            HomeSectionOrder.forEach { section ->
                // The few files opened last sit between the places and the libraries.
                if (section == HomeSection.Libraries && state.homeRecents.isNotEmpty()) {
                    item(key = "header-recent", span = { GridItemSpan(maxLineSpan) }) { HeadingText(stringResource(R.string.shortcut_recents)) }
                    items(state.homeRecents, key = { "recent-${it.path}" }, span = { GridItemSpan(maxLineSpan) }) { entry ->
                        RecentRow(entry) { actions.onOpen(entry) }
                    }
                }
                val tiles = buildList {
                    if (section == HomeSection.Storage) volumes.forEach { add(HomeTileItem.Volume(it)) }
                    state.homeLayout.visible(section).forEach { add(HomeTileItem.Entry(it)) }
                }
                if (tiles.isEmpty()) return@forEach
                val folds = section == HomeSection.FileTypes
                item(key = "header-${section.name}", span = { GridItemSpan(maxLineSpan) }) {
                    if (folds) FoldingHeading(stringResource(section.title()), typesOpen) { typesOpen = !typesOpen } else SectionHeading(section)
                }
                // The file types overlap Gallery and Music, so they stay folded until asked for.
                if (folds && !typesOpen) return@forEach
                // A row size that leaves no orphan tile on the last line, whatever the width (six types are three by two).
                val span = HomeGridColumns / homeRowSize(tiles.size, if (section == HomeSection.Storage) storageAcross else across)
                items(tiles, key = { tile -> tile.key() }, span = { GridItemSpan(span) }) { tile ->
                    // The Storage tiles are a little taller (a volume has a gauge under its name), all of them the same.
                    val minHeight = if (section == HomeSection.Storage) 112.dp else 96.dp
                    when (tile) {
                        is HomeTileItem.Entry -> HomeTile(
                            label = stringResource(tile.entry.label()),
                            icon = tile.entry.glyph(),
                            tint = tile.entry.tint(),
                            count = state.homeCounts[tile.entry],
                            detail = state.homeCounts.bytesOf(tile.entry)?.let { Formatter.formatShortFileSize(context, it) },
                            usedFraction = null,
                            minHeight = minHeight,
                            onClick = { actions.onOpenEntry(tile.entry) },
                        )
                        is HomeTileItem.Volume -> {
                            val space = state.homeCounts.spaceOf(tile.volume.path)
                            HomeTile(
                                label = tile.volume.label ?: stringResource(R.string.storage_root),
                                icon = Glyphs.Drive,
                                tint = tints.other,
                                count = null,
                                detail = space?.let { stringResource(R.string.home_free_space, Formatter.formatShortFileSize(context, it.freeBytes)) },
                                usedFraction = space?.usedFraction,
                                minHeight = minHeight,
                                onClick = { actions.onNavigate(File(tile.volume.path)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Storage first, then the libraries and the file types (the order inside each section is the user's). */
private val HomeSectionOrder = listOf(HomeSection.Storage, HomeSection.Libraries, HomeSection.FileTypes)

private fun HomeTileItem.key(): String = when (this) {
    is HomeTileItem.Entry -> "entry-${entry.name}"
    is HomeTileItem.Volume -> "volume-${volume.path}"
}

/** The narrowest an ordinary tile gets: three across on a phone, more on a tablet. */
private val HomeTileMinWidth = 104.dp

@Composable
private fun SectionHeading(section: HomeSection) = HeadingText(stringResource(section.title()))

/** A section title that folds its tiles: a small triangle says whether they are shown, and the whole row is the button. */
@Composable
private fun FoldingHeading(text: String, open: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (open) R.string.home_fold else R.string.home_unfold)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = label, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HeadingText(text)
        Text(if (open) "▾" else "▸", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HeadingText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp, bottom = 0.dp),
    )
}

/**
 * One tile: a thin frame on the page's own ground, with nothing behind it. Its colour is the entry's own (the same soft colours as the icons
 * of the lists), on the badge and the frame only, so the tiles tell each other apart without any fill. The text stays neutral: the count is
 * the large figure, the name sits under the badge, and the last line is the weight of the content or, for a volume, the room left under a
 * thin gauge. The whole tile is the button, so a screen reader says "Images, 3 902, 12 MB".
 */
@Composable
private fun HomeTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    count: Int?,
    detail: String?,
    usedFraction: Float?,
    minHeight: Dp,
    onClick: () -> Unit,
) {
    val style = LocalUiStyle.current
    val shape = RoundedCornerShape(style.badgeCorner)
    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth().alpha(if (count == 0) 0.55f else 1f).clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.heightIn(min = minHeight).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(32.dp).clip(RoundedCornerShape(style.badgeCorner)).background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                if (count != null) {
                    val figure = formatCount(count)
                    // A long figure ("12 345") steps down a size so it never pushes the badge out.
                    Text(
                        figure,
                        style = if (figure.length <= 5) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            // Automatic hyphenation: a long name ("Téléchargements") is wider than a narrow tile and would otherwise break mid-word.
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.Auto, fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (usedFraction != null) {
                LinearProgressIndicator(
                    progress = { usedFraction },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = tint,
                    trackColor = tint.copy(alpha = 0.20f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
            Text(
                detail ?: " ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun HomeSection.title(): Int = when (this) {
    HomeSection.Libraries -> R.string.home_libraries
    HomeSection.FileTypes -> R.string.home_file_types
    HomeSection.Storage -> R.string.home_storage
}

/** The search field of the home page: a frame like the tiles; a tap opens the search over the volume being browsed. */
@Composable
private fun HomeSearchField(onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Surface(
        shape = RoundedCornerShape(style.badgeCorner),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Glyphs.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Text(
                stringResource(R.string.home_search),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

/** One recently opened file: its icon, its name and the folder it is in. */
@Composable
private fun RecentRow(entry: FileEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(entry.type.glyph(), contentDescription = null, tint = LocalTypeTints.current.of(entry.type), modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                File(entry.path).parentFile?.name.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
