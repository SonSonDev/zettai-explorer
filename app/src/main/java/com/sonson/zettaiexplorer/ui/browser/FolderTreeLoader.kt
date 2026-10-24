package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The tablet folder tree, split from the ViewModel: which folders are open, and their sub-folders listed on demand. */
internal class FolderTreeLoader(
    private val state: MutableStateFlow<BrowserState>,
    private val source: FileSource,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null

    fun toggle(path: String) {
        state.update {
            it.copy(treeExpanded = if (path in it.treeExpanded) it.treeExpanded - path else it.treeExpanded + path)
        }
        refresh()
    }

    /** Lists the sub-folders of every open tree folder, publishing each result as soon as it is known. */
    fun refresh() {
        job?.cancel()
        val request = state.value
        job = scope.launch {
            for (path in request.treeExpanded) {
                val folders = (source.list(File(path), request.showHidden) as? ListResult.Success)?.entries.orEmpty()
                    .filter { it.isDirectory }
                    .sortedBy { it.name.lowercase() }
                    .map { File(it.path) }
                state.update { it.copy(treeChildren = it.treeChildren + (path to folders)) }
            }
        }
    }
}
