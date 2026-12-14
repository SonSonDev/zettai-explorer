package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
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
            title = { Text(stringResource(R.string.home_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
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

/**
 * The options menu: Refresh, the two display switches, one fold (Tools: duplicates, rules, exports) that opens in place under its title,
 * then Trash and Settings. The fold is closed each time the menu opens, so it always starts short.
 */
@Composable
private fun OptionsMenu(
    state: BrowserState,
    onToggleHidden: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenTidy: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenExports: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenCleanup: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenFtp: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onGoToPath: () -> Unit,
    onNewTab: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var toolsOpen by remember { mutableStateOf(false) }
    fun close() {
        expanded = false
        toolsOpen = false
    }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = ::close, modifier = Modifier.widthIn(min = MenuMinWidth)) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.tab_new)) },
            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) },
            onClick = {
                onNewTab()
                close()
            },
        )
        // A folder can only be made in a real folder: not on the home page, not in a list of results.
        if (!state.home && !state.inResults) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_folder_title)) },
                leadingIcon = { MenuIcon(Glyphs.Folder) },
                onClick = {
                    onNewFolder()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.new_file_title)) },
                leadingIcon = { MenuIcon(Glyphs.File) },
                onClick = {
                    onNewFile()
                    close()
                },
            )
        }
        // Opens a folder named by its path: from anywhere, the home page and the lists of results included.
        DropdownMenuItem(
            text = { Text(stringResource(R.string.goto_title)) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) },
            onClick = {
                onGoToPath()
                close()
            },
        )
        // Reads the folder again, for what changed while the app was open (an export that has just finished, a download).
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_refresh)) },
            leadingIcon = { MenuIcon(Glyphs.Refresh) },
            onClick = {
                onRefresh()
                close()
            },
        )
        // Switches about how a folder is shown: nothing to switch on the home page.
        if (!state.home) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.view_grid)) },
                // Empty, only so the text lines up with the entries that have an icon.
                leadingIcon = { Spacer(Modifier.size(24.dp)) },
                trailingIcon = { Switch(checked = state.viewMode == ViewMode.Grid, onCheckedChange = null) },
                onClick = {
                    onToggleViewMode()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.show_hidden)) },
                leadingIcon = { Spacer(Modifier.size(24.dp)) },
                trailingIcon = { Switch(checked = state.showHidden, onCheckedChange = null) },
                onClick = {
                    onToggleHidden()
                    close()
                },
            )
        }
        FoldTitle(R.string.menu_tools, open = toolsOpen) { toolsOpen = !toolsOpen }
        if (toolsOpen) {
            // A result list (a type view, a search, the favourites) is not a folder: duplicates are searched where the user is.
            DropdownMenuItem(
                text = { Text(stringResource(R.string.duplicates_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Copy) },
                enabled = !state.inResults && !state.home,
                onClick = {
                    onOpenDuplicates()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.cleanup_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Drive) },
                onClick = {
                    onOpenCleanup()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vault_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                onClick = {
                    onOpenVault()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.tidy_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Stack) },
                onClick = {
                    onOpenTidy()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rules_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Funnel) },
                onClick = {
                    onOpenRules()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.terminal_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Terminal) },
                enabled = !state.inResults,
                onClick = {
                    onOpenTerminal()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ftp_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Transfer) },
                onClick = {
                    onOpenFtp()
                    close()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.exports_title)) },
                modifier = Modifier.padding(start = FoldIndent),
                leadingIcon = { MenuIcon(Glyphs.Video) },
                onClick = {
                    onOpenExports()
                    close()
                },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.trash_title)) },
            leadingIcon = { MenuIcon(Glyphs.Trash) },
            onClick = {
                onOpenTrash()
                close()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.settings_title)) },
            leadingIcon = { MenuIcon(Glyphs.Sliders) },
            onClick = {
                onOpenSettings()
                close()
            },
        )
    }
}

/** How far the entries of an open fold are pushed in, so they read as belonging to the title above them. */
/** Wide enough for the entries under "Tools", so opening it does not widen the menu. */
private val MenuMinWidth = 240.dp

private val FoldIndent = 16.dp

/** The title row of a fold: a chevron says it opens, and a screen reader is told whether it is open. */
@Composable
private fun FoldTitle(label: Int, open: Boolean, onClick: () -> Unit) {
    val state = stringResource(if (open) R.string.menu_expanded else R.string.menu_collapsed)
    DropdownMenuItem(
        text = { Text(stringResource(label), style = MaterialTheme.typography.titleSmall) },
        modifier = Modifier.semantics { stateDescription = state },
        // Empty, only so the title's text lines up with the entries that have an icon.
        leadingIcon = { Spacer(Modifier.size(24.dp)) },
        trailingIcon = {
            Icon(
                if (open) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onClick = onClick,
    )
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
