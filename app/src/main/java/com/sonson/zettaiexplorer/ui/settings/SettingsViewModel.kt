package com.sonson.zettaiexplorer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.ExcludedFolderInput
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.parentInPicker
import com.sonson.zettaiexplorer.domain.resolveExcludedFolder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Why a typed folder was not excluded; null in [ExclusionForm] means nothing is wrong. */
enum class ExclusionProblem { Invalid, Outside, WholeVolume, NotAFolder }

/**
 * The folder picker of the settings page: [dir] null shows the mounted storages ([volumes]); otherwise the sub-folders of [dir]
 * (hidden ones left out), sorted by name ignoring case.
 */
data class PickerState(val dir: File?, val folders: List<File>, val volumes: List<StorageRoot>)

/** The "add an excluded folder" field: what is typed, and the problem with the last attempt. */
data class ExclusionForm(val typed: String = "", val problem: ExclusionProblem? = null)

/**
 * The settings page: the appearance, and the folders excluded from scans. [appearance] is null until the stored choice has been
 * read, so the first frame is never drawn in the wrong theme. Writes run on the application scope: a tap is never lost if the
 * screen goes away.
 */
class SettingsViewModel(
    private val store: SettingsStore,
    private val exclusions: ExclusionStore,
    private val volumes: VolumeSource,
    private val source: FileSource,
    private val operationScope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    val appearance: StateFlow<Appearance?> = store.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The excluded folders, sorted; null while they are being read. */
    val excluded: StateFlow<List<String>?> = exclusions.paths.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _form = MutableStateFlow(ExclusionForm())
    val form: StateFlow<ExclusionForm> = _form.asStateFlow()

    fun setTheme(choice: ThemeChoice) {
        operationScope.launch { store.setTheme(choice) }
    }

    fun setFont(choice: FontChoice) {
        operationScope.launch { store.setFont(choice) }
    }

    fun typeExcluded(text: String) = _form.update { it.copy(typed = text, problem = null) }

    /** Checks the typed folder against the mounted storages and excludes it, or says what is wrong and changes nothing. */
    fun addExcluded() {
        val typed = _form.value.typed
        viewModelScope.launch {
            val roots = withContext(io) { volumes.roots() }.map { it.dir }
            val input = withContext(io) { resolveExcludedFolder(typed, roots) }
            when (input) {
                is ExcludedFolderInput.Ok -> {
                    operationScope.launch { exclusions.add(input.folder.path) }
                    _form.value = ExclusionForm()
                }
                ExcludedFolderInput.Empty -> Unit
                ExcludedFolderInput.Invalid -> _form.update { it.copy(problem = ExclusionProblem.Invalid) }
                ExcludedFolderInput.Outside -> _form.update { it.copy(problem = ExclusionProblem.Outside) }
                ExcludedFolderInput.WholeVolume -> _form.update { it.copy(problem = ExclusionProblem.WholeVolume) }
                ExcludedFolderInput.NotAFolder -> _form.update { it.copy(problem = ExclusionProblem.NotAFolder) }
            }
        }
    }

    fun removeExcluded(path: String) {
        operationScope.launch { exclusions.remove(path) }
    }

    // --- folder picker

    private val _picker = MutableStateFlow<PickerState?>(null)
    val picker: StateFlow<PickerState?> = _picker.asStateFlow()

    /** Opens the picker on the list of mounted storages. */
    fun openPicker() {
        viewModelScope.launch { _picker.value = storagesState() }
    }

    fun closePicker() {
        _picker.value = null
    }

    /** Shows the sub-folders of [folder]. */
    fun pickerOpen(folder: File) {
        viewModelScope.launch {
            val roots = _picker.value?.volumes ?: withContext(io) { volumes.roots() }
            val children = (source.list(folder, showHidden = false) as? ListResult.Success)?.entries.orEmpty()
                .filter { it.isDirectory }
                .sortedBy { it.name.lowercase() }
                .map { File(it.path) }
            _picker.value = PickerState(folder, children, roots)
        }
    }

    /** One level up, or back to the list of storages from a storage root. */
    fun pickerUp() {
        val current = _picker.value ?: return
        val dir = current.dir ?: return
        val parent = parentInPicker(dir, current.volumes.map { it.dir })
        if (parent == null) openPicker() else pickerOpen(parent)
    }

    /** Excludes the folder being shown, or stops excluding it when it already is. Nothing from the list of storages. */
    fun pickerToggleCurrent() {
        val dir = _picker.value?.dir ?: return
        operationScope.launch {
            if (dir.path in exclusions.paths.first()) exclusions.remove(dir.path) else exclusions.add(dir.path)
        }
    }

    private suspend fun storagesState(): PickerState {
        val roots = withContext(io) { volumes.roots() }
        return PickerState(dir = null, folders = roots.map { it.dir }, volumes = roots)
    }
}
