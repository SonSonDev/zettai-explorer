package com.sonson.zettaiexplorer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.ExcludedFolderInput
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.resolveExcludedFolder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Why a typed folder was not excluded; null in [ExclusionForm] means nothing is wrong. */
enum class ExclusionProblem { Invalid, Outside, WholeVolume, NotAFolder }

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
}
