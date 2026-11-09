package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.archive.ArchiveJob
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker
import com.sonson.zettaiexplorer.domain.zipName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * "Zip" in the explorer's selection bar, split from the ViewModel: hands the selection to the background runner and turns the end of any
 * archive job (this one, or an extraction started in an archive screen) into a message and a reload.
 */
internal class ArchiveCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    events: Channel<BrowserEvent>,
    private val runner: ArchiveRunner,
    private val tracker: ArchiveTracker,
    scope: CoroutineScope,
    reload: () -> Unit,
) {
    init {
        scope.launch {
            tracker.finished.collect { result ->
                events.send(BrowserEvent.ArchiveFinished(result))
                reload()
            }
        }
    }

    /** Zips the selection into a new file in the folder being browsed. Does nothing in a list of results (there is no one folder) or while another job runs. */
    fun zip() {
        val current = state.value
        if (current.inResults || current.selection.isEmpty() || tracker.busy) return
        val sources = current.selection.toList()
        val name = zipName(sources.map(::File), current.dir)
        runner.start(ArchiveJob(UUID.randomUUID().toString(), ArchiveKind.Zip, current.dir.path, name, sources))
        state.update { it.copy(selection = emptySet()) }
    }

    fun cancel() = runner.cancel()
}
