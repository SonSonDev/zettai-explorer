package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R

/** The tabs of folders, shown from two tabs: a tap switches, the cross closes, "+" opens a new one at the home. */
@Composable
fun TabStrip(state: BrowserState, onSelect: (Int) -> Unit, onClose: (Int) -> Unit, onNew: () -> Unit) {
    val views = state.tabViews
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        val listState = rememberLazyListState()
        // Keeps the active tab in view: a new tab opens past the edge, and a switch can come from Back closing one.
        LaunchedEffect(state.activeTab, views.size) { listState.animateScrollToItem(state.activeTab) }
        LazyRow(Modifier.weight(1f), state = listState) {
            itemsIndexed(views) { index, view ->
                val active = index == state.activeTab
                val title = view.title(state)
                Row(
                    Modifier
                        .height(48.dp)
                        .widthIn(max = 180.dp)
                        .background(if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                        .clickable(role = Role.Tab) { onSelect(index) }
                        .semantics { selected = active }
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    val closeLabel = stringResource(R.string.tab_close, title)
                    IconButton(onClick = { onClose(index) }, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = closeLabel }) {
                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.height(18.dp))
                    }
                }
            }
        }
        IconButton(onClick = onNew) {
            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.tab_new))
        }
    }
    HorizontalDivider()
}

@Composable
private fun TabView.title(state: BrowserState): String = when {
    home -> stringResource(R.string.home_title)
    typeFilter != null -> stringResource(typeFilter.label())
    favouritesView -> stringResource(R.string.shortcut_favourites)
    atRoot -> state.roots.firstOrNull { it.path == root.path }?.label ?: stringResource(R.string.storage_root)
    else -> dir.name
}
