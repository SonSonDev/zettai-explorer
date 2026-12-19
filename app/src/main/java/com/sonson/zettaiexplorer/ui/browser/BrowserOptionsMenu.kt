package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.ui.theme.Glyphs

// The overflow menu of the explorer's top bar, with its folds.

/**
 * The options menu: Refresh, the two display switches, one fold (Tools: duplicates, rules, exports) that opens in place under its title,
 * then Trash and Settings. The fold is closed each time the menu opens, so it always starts short.
 */
@Composable
internal fun OptionsMenu(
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
internal val MenuMinWidth = 240.dp

internal val FoldIndent = 16.dp

/** The title row of a fold: a chevron says it opens, and a screen reader is told whether it is open. */
@Composable
internal fun FoldTitle(label: Int, open: Boolean, onClick: () -> Unit) {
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
internal fun MenuIcon(icon: ImageVector) =
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))

internal fun SortKey.label(): Int = when (this) {
    SortKey.Name -> R.string.sort_name
    SortKey.Modified -> R.string.sort_modified
    SortKey.Size -> R.string.sort_size
    SortKey.Type -> R.string.sort_type
}
