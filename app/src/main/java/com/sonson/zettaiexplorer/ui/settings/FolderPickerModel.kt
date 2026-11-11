package com.sonson.zettaiexplorer.ui.settings

import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.parentInPicker
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The folder picker's state: [dir] null shows the mounted storages ([volumes]); otherwise the sub-folders of [dir]
 * (hidden ones left out), sorted by name ignoring case.
 */
data class PickerState(val dir: File?, val folders: List<File>, val volumes: List<StorageRoot>)

/**
 * The browsing side of the folder picker, shared by the settings page (folders to exclude) and the Gallery (folders of a collection):
 * it only moves around the folders; what the action under the list does is up to the screen that owns it. [state] is null while closed.
 */
class FolderPickerModel(
    private val volumes: VolumeSource,
    private val source: FileSource,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    private val _state = MutableStateFlow<PickerState?>(null)
    val state: StateFlow<PickerState?> = _state.asStateFlow()

    /** Opens the picker on the list of mounted storages; with only one, inside it (a list of one is a useless first step). */
    fun open() {
        scope.launch {
            val storages = storagesState()
            val only = storages.volumes.singleOrNull()
            if (only != null) openFolder(only.dir) else _state.value = storages
        }
    }

    fun close() {
        _state.value = null
    }

    /** Shows the sub-folders of [folder]. */
    fun openFolder(folder: File) {
        scope.launch {
            val roots = _state.value?.volumes ?: withContext(io) { volumes.roots() }
            val children = (source.list(folder, showHidden = false) as? ListResult.Success)?.entries.orEmpty()
                .filter { it.isDirectory }
                .sortedBy { it.name.lowercase() }
                .map { File(it.path) }
            _state.value = PickerState(folder, children, roots)
        }
    }

    /** One level up, or back to the list of storages from a storage root. */
    fun up() {
        val current = _state.value ?: return
        val dir = current.dir ?: return
        val parent = parentInPicker(dir, current.volumes.map { it.dir })
        if (parent == null) open() else openFolder(parent)
    }

    private suspend fun storagesState(): PickerState {
        val roots = withContext(io) { volumes.roots() }
        return PickerState(dir = null, folders = roots.map { it.dir }, volumes = roots)
    }
}
