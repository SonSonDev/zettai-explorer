package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import java.io.File
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * "Move to…" and "Copy to…" of the selection bar: the folder picker chooses the destination, then the selection goes to the explorer's
 * paste ([start]: clashes asked, background job), without touching the clipboard. Nothing is sent that cannot go there (a folder into
 * itself or below itself, a move into the folder an item already lies in).
 */
internal class TransferCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val picker: FolderPickerModel,
    private val start: (List<String>, File, ClipboardMode) -> Unit,
) {
    fun request(mode: ClipboardMode) {
        if (state.value.selection.isEmpty()) return
        state.update { it.copy(transfer = mode) }
        picker.open()
    }

    fun cancel() {
        state.update { it.copy(transfer = null) }
        picker.close()
    }

    /** The folder shown in the picker is the destination; nothing is chosen from the list of storages. */
    fun confirm() {
        val current = state.value
        val mode = current.transfer ?: return
        val destination = picker.state.value?.dir ?: return
        val paths = current.selection.filter { path ->
            val inside = destination.path == path || destination.path.startsWith(path + File.separator)
            val alreadyThere = mode == ClipboardMode.Cut && File(path).parent == destination.path
            !inside && !alreadyThere
        }
        state.update { it.copy(transfer = null, selection = emptySet()) }
        picker.close()
        if (paths.isEmpty()) events.trySend(BrowserEvent.AlreadyThere) else start(paths, destination, mode)
    }
}
