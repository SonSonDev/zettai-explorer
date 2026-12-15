package com.sonson.zettaiexplorer.ui.audio

import androidx.compose.runtime.Composable
import com.sonson.zettaiexplorer.R
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.LibraryPanel
import com.sonson.zettaiexplorer.ui.library.panelSwitch
import com.sonson.zettaiexplorer.ui.library.panelView
import com.sonson.zettaiexplorer.ui.theme.Glyphs

private fun AudioTab.icon(): ImageVector = when (this) {
    AudioTab.Songs -> Glyphs.Audio
    AudioTab.Albums -> Glyphs.Disc
    AudioTab.Artists -> Glyphs.Person
    AudioTab.Folders -> Glyphs.Folder
}

/** The music library's panel: its four lists. */
@Composable
fun MusicPanel(viewModel: AudioLibraryViewModel, links: LibraryLinks, close: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LibraryPanel(HomeEntry.Music, links) {
        AudioTab.entries.forEach { tab ->
            panelView("tab:${tab.name}", tab.label(), tab.icon(), state.tab == tab) {
                viewModel.selectTab(tab)
                close()
            }
        }
        if (state.vaultOpen) panelSwitch("vault-only", R.string.library_vault_only, Glyphs.Padlock, state.vaultOnly, viewModel::setVaultOnly)
    }
}
