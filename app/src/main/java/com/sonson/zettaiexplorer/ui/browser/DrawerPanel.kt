package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.library.PanelFooter
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeSection
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.glyph
import java.io.File

/**
 * The phone drawer: the app's icon and name on one line, then "Home", the entries the user shows (the same list as the home page) and
 * one entry per mounted volume, the internal storage first. No folder tree: browsing deeper is done in the explorer itself.
 */
@Composable
internal fun DrawerPanel(
    state: BrowserState,
    actions: BrowserActions,
    modifier: Modifier = Modifier,
    outsideExplorer: Boolean = false,
    currentEntry: HomeEntry? = null,
) {
    val volumes = state.roots.ifEmpty { listOf(StorageRoot(state.root.path, null, true)) }
    Column(modifier) {
        LazyColumn(Modifier.weight(1f)) {
            item(key = "header") { DrawerHeader() }
            item(key = "divider") { HorizontalDivider(Modifier.padding(bottom = 8.dp)) }
            homeEntryItems(state, actions, outsideExplorer, currentEntry)
            item(key = "divider-volumes") { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            items(volumes, key = { "volume-${it.path}" }) { volume ->
                PaneRow(
                    label = volume.label ?: stringResource(R.string.storage_root),
                    selected = !outsideExplorer && !state.home && !state.inTypeView && !state.favouritesView && state.dir.path == volume.path,
                    icon = Glyphs.Drive,
                    onClick = { actions.onNavigate(volume.dir) },
                )
            }
        }
        PanelFooter(actions.onOpenVault, actions.onOpenSettings)
    }
}

/**
 * "Home", then the entries the user shows, one block per section (Libraries, File types, Storage) with a thin rule between the blocks and
 * after "Home". A section with nothing left to show leaves no rule behind. Shared by the drawer and the tablet pane.
 */
internal fun LazyListScope.homeEntryItems(
    state: BrowserState,
    actions: BrowserActions,
    outsideExplorer: Boolean = false,
    currentEntry: HomeEntry? = null,
) {
    item(key = "home") { PaneRow(stringResource(R.string.home_title), state.home && !outsideExplorer, Glyphs.Home, onClick = actions.onGoHome) }
    HomeSection.entries.forEach { section ->
        val entries = state.homeLayout.visible(section)
        if (entries.isEmpty()) return@forEach
        item(key = "rule-${section.name}") { HorizontalDivider(Modifier.padding(vertical = 4.dp)) }
        items(entries, key = { "entry-${it.name}" }) { entry -> HomeEntryRow(entry, state, actions, outsideExplorer, currentEntry) }
    }
}

/**
 * A row of the drawer or the tablet pane for [entry]: selected while that view is the one shown. On a page other than the explorer
 * ([outsideExplorer]: the Gallery, the music library, the trash...) only that page's own entry, [currentEntry], is selected.
 */
@Composable
internal fun HomeEntryRow(
    entry: HomeEntry,
    state: BrowserState,
    actions: BrowserActions,
    outsideExplorer: Boolean = false,
    currentEntry: HomeEntry? = null,
) {
    val selected = if (outsideExplorer) entry == currentEntry else !state.home && when (entry) {
        HomeEntry.Favourites -> state.favouritesView
        else -> entry.typeFilter != null && state.typeFilter == entry.typeFilter
    }
    PaneRow(stringResource(entry.label()), selected, entry.glyph(), entry.tint()) { actions.onOpenEntry(entry) }
}

/**
 * The launcher icon (the same folder on its blue square) and the app's name on one line. The icon has the size and corners of a
 * list thumbnail (the style's `badgeSize` and `badgeCorner`), so the header sits in the same scale as the rows below it.
 */
@Composable
private fun DrawerHeader() {
    val style = LocalUiStyle.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The adaptive icon itself is XML, which painterResource cannot draw: use its raster layer, enlarged to drop the safe-zone margin.
        Box(
            Modifier.size(style.badgeSize).clip(RoundedCornerShape(style.badgeCorner)).background(Color(0xFFF2F0EB)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.mipmap.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(style.badgeSize).scale(1.6f))
        }
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
