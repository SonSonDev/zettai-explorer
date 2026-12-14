package com.sonson.zettaiexplorer.ui.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.ui.library.LibraryLinks
import com.sonson.zettaiexplorer.ui.library.LibraryPanel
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
    }
}
