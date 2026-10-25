package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextButton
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
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.ui.theme.Glyphs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowserTopBar(state: BrowserState, actions: BrowserActions, onMenu: (() -> Unit)? = null) {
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
                TextButton(onClick = actions.onSelectAll) { Text(stringResource(R.string.action_select_all)) }
            },
        )
        return
    }
    if (state.searchOpen) {
        SearchTopBar(state.query, state.searchActive, actions)
        return
    }
    TopAppBar(
        title = {
            Text(
                text = when {
                    state.typeFilter != null -> stringResource(state.typeFilter.label())
                    state.favouritesView -> stringResource(R.string.shortcut_favourites)
                    state.atRoot -> state.rootLabel ?: stringResource(R.string.storage_root)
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
            } else if (onMenu != null) {
                MenuButton(onMenu)
            }
        },
        actions = {
            // Where the back arrow takes the left slot, the menu button joins the actions.
            if (onMenu != null && (!state.atRoot || state.inTypeView || state.favouritesView)) MenuButton(onMenu)
            IconButton(onClick = actions.onOpenSearch) {
                Icon(Icons.Default.Search, contentDescription = stringResource(R.string.action_search))
            }
            OptionsMenu(state, actions.onSort, actions.onToggleHidden, actions.onToggleViewMode, actions.onOpenTrash, actions.onOpenRules, actions.onOpenExports, actions.onOpenDuplicates, actions.onOpenSettings, actions.onRefresh)
        },
    )
}

/**
 * The top bar while searching: Back closes the search, the field holds the text, a cross clears it. The field keeps its
 * own text state (like the rename dialog) so fast typing is never fought by the round trip through the ViewModel.
 */
@Composable
private fun MenuButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.action_menu))
    }
}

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

@Composable
private fun OptionsMenu(
    state: BrowserState,
    onSort: (SortOrder) -> Unit,
    onToggleHidden: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenExports: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        // Reads the folder again, for what changed while the app was open (an export that has just finished, a download).
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_refresh)) },
            leadingIcon = { MenuIcon(Glyphs.Refresh) },
            onClick = {
                onRefresh()
                expanded = false
            },
        )
        SortKey.entries.forEach { key ->
            DropdownMenuItem(
                text = { Text(stringResource(key.label())) },
                leadingIcon = {
                    RadioButton(selected = state.sort.key == key, onClick = null)
                },
                onClick = {
                    // Choosing the active key again flips the direction.
                    val descending = state.sort.key == key && !state.sort.descending
                    onSort(SortOrder(key, descending))
                    expanded = false
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.show_hidden)) },
            trailingIcon = { Switch(checked = state.showHidden, onCheckedChange = null) },
            onClick = {
                onToggleHidden()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.view_grid)) },
            trailingIcon = { Switch(checked = state.viewMode == ViewMode.Grid, onCheckedChange = null) },
            onClick = {
                onToggleViewMode()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.rules_title)) },
            leadingIcon = { MenuIcon(Glyphs.Funnel) },
            onClick = {
                onOpenRules()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.exports_title)) },
            leadingIcon = { MenuIcon(Glyphs.Video) },
            onClick = {
                onOpenExports()
                expanded = false
            },
        )
        // A result list (a type view, a search, the favourites) is not a folder: duplicates are searched where the user is.
        DropdownMenuItem(
            text = { Text(stringResource(R.string.duplicates_title)) },
            leadingIcon = { MenuIcon(Glyphs.Copy) },
            enabled = !state.inResults,
            onClick = {
                onOpenDuplicates()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.settings_title)) },
            leadingIcon = { MenuIcon(Glyphs.Sliders) },
            onClick = {
                onOpenSettings()
                expanded = false
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.trash_title)) },
            leadingIcon = { MenuIcon(Glyphs.Trash) },
            onClick = {
                onOpenTrash()
                expanded = false
            },
        )
    }
}

@Composable
private fun MenuIcon(icon: ImageVector) =
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))

private fun SortKey.label(): Int = when (this) {
    SortKey.Name -> R.string.sort_name
    SortKey.Modified -> R.string.sort_modified
    SortKey.Size -> R.string.sort_size
    SortKey.Type -> R.string.sort_type
}
