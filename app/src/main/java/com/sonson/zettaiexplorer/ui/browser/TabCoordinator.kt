package com.sonson.zettaiexplorer.ui.browser

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/**
 * The folder tabs: opening, switching and closing. The state functions that swap a tab's view into the live fields live in `BrowserState.kt`;
 * this only decides when the listing and the home's counts must be read again.
 */
internal class TabCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val startRoot: File,
    private val cancelSearch: () -> Unit,
    private val reload: () -> Unit,
    private val refreshHome: () -> Unit,
) {
    /** Opens a new tab at the home (the clipboard and the paste progress are shared by every tab). */
    fun open() {
        cancelSearch()
        state.update { it.newTab(startRoot) }
        reload()
        refreshHome()
    }

    fun select(index: Int) = switchTab { it.selectTab(index) }

    fun close(index: Int) = switchTab { it.closeTab(index) }

    private fun switchTab(change: (BrowserState) -> BrowserState) {
        cancelSearch()
        val before = state.value
        val after = change(before)
        if (after == before) return
        state.value = after
        if (before.activeTab != after.activeTab || before.tabs.size != after.tabs.size) {
            reload()
            if (after.home) refreshHome()
        }
    }
}
