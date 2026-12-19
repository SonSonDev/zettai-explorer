package com.sonson.zettaiexplorer.ui.home

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.style.TextOverflow
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.browser.FoldIndent
import com.sonson.zettaiexplorer.ui.browser.FoldTitle
import com.sonson.zettaiexplorer.ui.browser.MenuIcon
import com.sonson.zettaiexplorer.ui.browser.MenuMinWidth
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** The pages the home's overflow menu leads to (the tools of the explorer that need no folder, the trash and the Settings). */
internal class HomeMenuActions(
    val onRefresh: () -> Unit,
    val onOpenCleanup: () -> Unit,
    val onOpenVault: () -> Unit,
    val onOpenTidy: () -> Unit,
    val onOpenRules: () -> Unit,
    val onOpenTerminal: () -> Unit,
    val onOpenFtp: () -> Unit,
    val onOpenExports: () -> Unit,
    val onOpenTrash: () -> Unit,
    val onOpenSettings: () -> Unit,
)

/** The home page: the grid of tiles under a bar holding only the overflow menu. Stateful; [HomeContent] is the stateless grid. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomePage(
    viewModel: HomeViewModel,
    actions: HomeActions,
    menu: HomeMenuActions,
    miniPlayer: @Composable (padNavigationBar: Boolean) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = { HomeMenu(menu) },
            )
        },
        bottomBar = { miniPlayer(true) },
    ) { padding ->
        HomeContent(state, actions, Modifier.padding(padding).fillMaxSize())
    }
}

/** Refresh, one fold of tools, the trash and the Settings; the fold is closed each time the menu opens. */
@Composable
private fun HomeMenu(menu: HomeMenuActions) {
    var expanded by remember { mutableStateOf(false) }
    var toolsOpen by remember { mutableStateOf(false) }
    fun close() {
        expanded = false
        toolsOpen = false
    }
    @Composable
    fun Item(label: Int, icon: @Composable () -> Unit, indented: Boolean, onClick: () -> Unit) {
        DropdownMenuItem(
            text = { Text(stringResource(label)) },
            modifier = if (indented) Modifier.padding(start = FoldIndent) else Modifier,
            leadingIcon = icon,
            onClick = {
                onClick()
                close()
            },
        )
    }
    IconButton(onClick = { expanded = true }) {
        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_options))
    }
    DropdownMenu(expanded = expanded, onDismissRequest = ::close, modifier = Modifier.widthIn(min = MenuMinWidth)) {
        Item(R.string.action_refresh, { MenuIcon(Glyphs.Refresh) }, false, menu.onRefresh)
        FoldTitle(R.string.menu_tools, open = toolsOpen) { toolsOpen = !toolsOpen }
        if (toolsOpen) {
            Item(R.string.cleanup_title, { MenuIcon(Glyphs.Drive) }, true, menu.onOpenCleanup)
            Item(R.string.vault_title, { Icon(Icons.Default.Lock, contentDescription = null) }, true, menu.onOpenVault)
            Item(R.string.tidy_title, { MenuIcon(Glyphs.Stack) }, true, menu.onOpenTidy)
            Item(R.string.rules_title, { MenuIcon(Glyphs.Funnel) }, true, menu.onOpenRules)
            Item(R.string.terminal_title, { MenuIcon(Glyphs.Terminal) }, true, menu.onOpenTerminal)
            Item(R.string.ftp_title, { MenuIcon(Glyphs.Transfer) }, true, menu.onOpenFtp)
            Item(R.string.exports_title, { MenuIcon(Glyphs.Video) }, true, menu.onOpenExports)
        }
        HorizontalDivider()
        Item(R.string.trash_title, { MenuIcon(Glyphs.Trash) }, false, menu.onOpenTrash)
        Item(R.string.settings_title, { MenuIcon(Glyphs.Sliders) }, false, menu.onOpenSettings)
    }
}
