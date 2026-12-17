package com.sonson.zettaiexplorer.ui.receive

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.incoming.IncomingFiles
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import com.sonson.zettaiexplorer.ui.settings.PickerState
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReceivedFile(val path: String, val name: String, val sizeBytes: Long)

sealed interface ReceiveState {
    /** Reading what was shared into the app's cache: [done] of [total]. */
    data class Copying(val done: Int, val total: Int) : ReceiveState

    /** The files are in the cache, waiting for a destination; [skipped] could not be read. */
    data class Ready(val files: List<ReceivedFile>, val skipped: Int) : ReceiveState

    /** Nothing that was shared could be read. */
    data object Nothing : ReceiveState
}

/**
 * Files shared to the app by another one. They are first read into the app's cache (a stream has no path, and the link is only good while
 * the app is open), then the user picks where they go, and the explorer's own move takes them from there: clashes asked, a background job,
 * a cancel. What was not handed over is deleted from the cache when the screen goes away.
 */
class ReceiveViewModel(
    private val links: List<String>,
    private val incoming: IncomingFiles,
    volumes: VolumeSource,
    source: FileSource,
    operations: FileOperations,
    io: CoroutineDispatcher,
    /** Outlives the screen: what was not handed over is deleted after it has gone. */
    private val cleanupScope: CoroutineScope,
) : ViewModel() {
    private val _state = MutableStateFlow<ReceiveState>(ReceiveState.Copying(0, links.size))
    val state: StateFlow<ReceiveState> = _state.asStateFlow()

    private val pickerModel = FolderPickerModel(volumes, source, viewModelScope, io, makeFolder = operations::createFolder)
    val picker: StateFlow<PickerState?> = pickerModel.state

    private var copies = emptyList<File>()
    private var handedOver = false

    init {
        viewModelScope.launch {
            copies = incoming.copyAll(links.map(Uri::parse)) { done -> _state.value = ReceiveState.Copying(done, links.size) }
            _state.value = if (copies.isEmpty()) {
                ReceiveState.Nothing
            } else {
                ReceiveState.Ready(copies.map { ReceivedFile(it.path, it.name, it.length()) }, links.size - copies.size)
            }
        }
    }

    /** The files to move once a destination is chosen. */
    val paths: List<String> get() = copies.map { it.path }

    fun openPicker() = pickerModel.open()

    fun browse(folder: File) = pickerModel.openFolder(folder)

    fun pickerStorages() = pickerModel.open()

    fun closePicker() = pickerModel.close()

    fun createFolder(name: String) = pickerModel.createFolder(name)

    fun clearCreateProblem() = pickerModel.clearCreateProblem()

    /** The folder shown by the picker is the destination: it closes and says which (null when none is shown). */
    fun choose(): File? {
        val dir = picker.value?.dir ?: return null
        pickerModel.close()
        handedOver = true
        return dir
    }

    /** The files go elsewhere (the vault's own move): the cache copies are theirs now. */
    fun handOver() {
        handedOver = true
    }

    override fun onCleared() {
        if (handedOver || copies.isEmpty()) return
        val left = copies
        // The scope is gone with the ViewModel: the cleanup must not be cancelled with it.
        cleanupScope.launch { withContext(NonCancellable) { incoming.discard(left) } }
    }
}
