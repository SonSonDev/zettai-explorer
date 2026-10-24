package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The stars of the explorer, split from the ViewModel: keeps [BrowserState.favourites] in step with the database and
 * turns the star button into an add or a remove. Writes run on [operationScope] so they finish even if the screen goes.
 */
internal class FavouriteCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val store: FavouriteStore,
    private val scope: CoroutineScope,
    private val operationScope: CoroutineScope,
    private val reloadFavourites: () -> Unit,
) {
    init {
        scope.launch {
            store.paths.collect { paths ->
                val before = state.value.favourites
                state.update { it.copy(favourites = paths.toSet()) }
                if (state.value.favouritesView && paths.toSet() != before) reloadFavourites()
            }
        }
    }

    /** Stars the selection, or removes the stars when everything selected already has one. Leaves selection mode. */
    fun toggleSelection() {
        val current = state.value
        val paths = current.selection.toList()
        if (paths.isEmpty()) return
        val remove = current.selectionStarred
        state.update { it.copy(selection = emptySet()) }
        operationScope.launch { if (remove) store.remove(paths) else store.add(paths) }
    }

    fun remove(path: String) {
        operationScope.launch { store.remove(listOf(path)) }
    }
}
