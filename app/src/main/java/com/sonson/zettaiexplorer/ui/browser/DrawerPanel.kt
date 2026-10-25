package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.TypeFilter
import java.io.File

/**
 * The phone drawer: the app's icon and name in large letters, then the entries (Favourites, the type shortcuts, Downloads and
 * one entry per mounted volume, the internal storage first). No folder tree: browsing deeper is done in the explorer itself.
 */
@Composable
internal fun DrawerPanel(state: BrowserState, actions: BrowserActions, modifier: Modifier = Modifier) {
    val volumes = state.roots.ifEmpty { listOf(StorageRoot(state.root.path, null, true)) }
    LazyColumn(modifier) {
        item(key = "header") { DrawerHeader() }
        item(key = "divider") { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
        item(key = "favourites") {
            PaneRow(stringResource(R.string.shortcut_favourites), state.favouritesView, actions.onOpenFavourites)
        }
        items(TypeFilter.entries, key = { "type-${it.name}" }) { filter ->
            PaneRow(stringResource(filter.label()), state.typeFilter == filter) { actions.onOpenType(filter) }
        }
        item(key = "downloads") {
            PaneRow(stringResource(R.string.shortcut_downloads), false) {
                actions.onNavigate(File(state.primaryDir, "Download"))
            }
        }
        item(key = "divider-volumes") { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
        items(volumes, key = { "volume-${it.path}" }) { volume ->
            PaneRow(
                label = volume.label ?: stringResource(R.string.storage_root),
                selected = !state.inTypeView && !state.favouritesView && state.dir.path == volume.path,
                onClick = { actions.onNavigate(volume.dir) },
            )
        }
    }
}

/** The launcher icon (the same folder on its blue square) and the app's name, large. */
@Composable
private fun DrawerHeader() {
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(colorResource(R.color.ic_launcher_background)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(72.dp))
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
    }
}
