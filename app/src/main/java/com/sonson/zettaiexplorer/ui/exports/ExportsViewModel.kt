package com.sonson.zettaiexplorer.ui.exports

import androidx.lifecycle.ViewModel
import com.sonson.zettaiexplorer.data.video.ExportEntry
import com.sonson.zettaiexplorer.data.video.ExportStore
import com.sonson.zettaiexplorer.data.video.VideoExportStarter
import kotlinx.coroutines.flow.StateFlow

/** The list of exports (video exports and GIFs): the running ones with their progress, then the finished ones, newest first. */
class ExportsViewModel(
    private val store: ExportStore,
    private val starter: VideoExportStarter,
) : ViewModel() {
    val items: StateFlow<List<ExportEntry>> = store.items

    /** Stops one that waits or runs. */
    fun cancel(id: String) = starter.cancel(id)

    /** Takes the finished, failed and cancelled ones off the list; the files stay where they are. */
    fun clearFinished() = store.clearFinished()
}
