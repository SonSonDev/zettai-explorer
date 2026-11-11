package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * The "Properties" dialog of the one selected item. A folder's total size needs a walk of its tree, so the dialog opens at once
 * with what the listing already knows and the size fills in when the walk ends; closing the dialog stops the walk.
 */
internal class PropertiesCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val source: FileSource,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun request() {
        val current = state.value
        val path = current.selection.singleOrNull() ?: return
        val entry = (current.listing as? Listing.Content)?.entries.orEmpty().firstOrNull { it.path == path } ?: return
        job?.cancel()
        state.update { it.copy(properties = PropertiesInfo(entry)) }
        job = scope.launch {
            val size = source.measure(File(path))
            state.update { s -> s.copy(properties = s.properties?.takeIf { it.entry.path == path }?.copy(size = size) ?: s.properties) }
        }
    }

    fun dismiss() {
        job?.cancel()
        state.update { it.copy(properties = null) }
    }
}
