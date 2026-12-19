package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.ui.theme.Glyphs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserTopBar(state: BrowserState, actions: BrowserActions) {
    if (state.selecting) {
        TopAppBar(
            title = {
                Text(pluralStringResource(R.plurals.selected_count, state.selection.size, state.selection.size))
            },
            navigationIcon = {
                IconButton(onClick = actions.onClearSelection) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear_selection))
                }
            },
            actions = {
                QuietButton(onClick = actions.onSelectAll) { Text(stringResource(R.string.action_select_all)) }
            },
        )
        return
    }
    if (state.searchOpen) {
        SearchTopBar(state.query, state.searchActive, actions)
        return
    }
    if (state.home) {
        // The home has no folder: no search, no sort, no grid; the menu keeps Refresh, the tools, Trash and Settings.
        TopAppBar(
            title = { Text(stringResource(R.string.library_explorer), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            actions = {
                OptionsMenu(state, actions.onToggleHidden, actions.onToggleViewMode, actions.onOpenTrash, actions.onOpenRules, actions.onOpenTidy, actions.onOpenVault, actions.onOpenExports, actions.onOpenDuplicates, actions.onOpenCleanup, actions.onOpenTerminal, actions.onOpenFtp, actions.onOpenSettings, actions.onRefresh, actions.onNewFolder, actions.onNewFile, actions.onGoToPath, actions.onNewTab)
            },
        )
        return
    }
    TopAppBar(
        title = {
            Text(
                text = when {
                    state.typeFilter != null -> stringResource(state.typeFilter.label())
                    state.favouritesView -> stringResource(R.string.shortcut_favourites)
                    // The path bar under the title already names the volume; repeating it would say the same thing twice.
                    state.atRoot -> stringResource(R.string.library_explorer)
                    else -> state.dir.name
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            if (!state.atRoot || state.inTypeView || state.favouritesView) {
                IconButton(onClick = actions.onUp) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_up),
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = actions.onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.action_search))
            }
            SortMenu(state.sort, actions.onSort)
            OptionsMenu(state, actions.onToggleHidden, actions.onToggleViewMode, actions.onOpenTrash, actions.onOpenRules, actions.onOpenTidy, actions.onOpenVault, actions.onOpenExports, actions.onOpenDuplicates, actions.onOpenCleanup, actions.onOpenTerminal, actions.onOpenFtp, actions.onOpenSettings, actions.onRefresh, actions.onNewFolder, actions.onNewFile, actions.onGoToPath, actions.onNewTab)
        },
    )
}

/**
 * The top bar while searching: Back closes the search, the field holds the text, a cross clears it. The field keeps its
 * own text state (like the rename dialog) so fast typing is never fought by the round trip through the ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(query: String, canSaveRule: Boolean, actions: BrowserActions) {
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TopAppBar(
        title = {
            TextField(
                value = field,
                onValueChange = {
                    field = it
                    actions.onQueryChange(it.text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
        },
        navigationIcon = {
            IconButton(onClick = actions.onUp) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
            }
        },
        actions = {
            if (canSaveRule) {
                IconButton(onClick = actions.onSaveRule) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.rule_save))
                }
            }
            if (field.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        field = TextFieldValue("")
                        actions.onQueryChange("")
                    },
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
    )
}

/**
 * The sort button: a panel with the four keys and the two directions. It stays open while the user chooses, so changing the key and then
 * the direction (or the direction several times) is one tap each; a tap outside closes it.
 */
@Composable
private fun SortMenu(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Glyphs.Sort, contentDescription = stringResource(R.string.action_sort))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        // A fixed width so the keys make two equal columns; the chips already have a 48 dp touch height, so no extra gap between rows.
        Column(Modifier.width(296.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
            SortKey.entries.chunked(2).forEach { keys ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    keys.forEach { key ->
                        FilterChip(
                            selected = sort.key == key,
                            onClick = { onSort(sort.copy(key = key)) },
                            label = { Text(stringResource(key.label()), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                            // The check says "chosen" whatever the theme's tint, like the segmented buttons below.
                            leadingIcon = if (sort.key == key) ({ Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }) else null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.size(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !sort.descending,
                    onClick = { onSort(sort.copy(descending = false)) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text(stringResource(R.string.sort_ascending)) }
                SegmentedButton(
                    selected = sort.descending,
                    onClick = { onSort(sort.copy(descending = true)) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text(stringResource(R.string.sort_descending)) }
            }
        }
    }
}
