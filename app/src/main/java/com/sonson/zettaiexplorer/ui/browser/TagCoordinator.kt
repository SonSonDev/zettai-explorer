package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.tags.TagStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The tags of the explorer, split from the ViewModel: keeps [BrowserState.tags] in step with the database and applies the
 * tag dialog's choices to the selection. Writes run on [operationScope] so they finish even if the screen goes away.
 */
internal class TagCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val store: TagStore,
    scope: CoroutineScope,
    private val operationScope: CoroutineScope,
    private val reloadTagResults: () -> Unit,
) {
    init {
        scope.launch {
            store.tagsByPath.collect { tags ->
                val before = state.value.tags
                state.update { it.copy(tags = tags) }
                if (tags != before && state.value.showsStoredResults) reloadTagResults()
            }
        }
    }

    fun openDialog() = state.update { if (it.selecting) it.copy(tagging = true) else it }

    /** Closing the dialog leaves selection mode, like the star button. */
    fun closeDialog() = state.update { it.copy(tagging = false, selection = emptySet()) }

    /** Adds [name] to the whole selection, or removes it when every selected item already carries it. */
    fun toggle(name: String) {
        val current = state.value
        val paths = current.selection.toList()
        if (paths.isEmpty()) return
        val all = paths.all { name in current.tags[it].orEmpty() }
        operationScope.launch { if (all) store.remove(paths, name) else store.add(paths, name) }
    }

    /** A tag typed in the dialog's field goes on the whole selection. */
    fun create(typed: String) {
        val paths = state.value.selection.toList()
        if (paths.isEmpty()) return
        operationScope.launch { store.add(paths, typed) }
    }
}
