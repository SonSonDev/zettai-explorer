package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.domain.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** What the explorer remembers between launches: how a folder is sorted and whether it is shown as a grid. */
class BrowseViewPrefs(
    val sort: Flow<SortOrder>,
    val grid: Flow<Boolean>,
    val saveSort: suspend (SortOrder) -> Unit,
    val saveGrid: suspend (Boolean) -> Unit,
) {
    companion object {
        /** Remembers nothing: the defaults every time (tests). */
        val None = BrowseViewPrefs(flowOf(SortOrder()), flowOf(false), {}, {})
    }
}
