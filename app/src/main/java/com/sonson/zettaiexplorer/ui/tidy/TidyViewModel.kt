package com.sonson.zettaiexplorer.ui.tidy

import com.sonson.zettaiexplorer.domain.StorageRoot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.CreateFolderResult
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.tidy.TidyRuleStore
import com.sonson.zettaiexplorer.domain.TidyMove
import com.sonson.zettaiexplorer.domain.TidyRule
import com.sonson.zettaiexplorer.domain.parseExtensions
import com.sonson.zettaiexplorer.domain.takenExtensions
import com.sonson.zettaiexplorer.domain.tidyPlan
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import com.sonson.zettaiexplorer.ui.settings.PickerState
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The line being added (id 0) or changed. [extensions] is the text as typed. */
data class TidyDraft(
    val id: Long = 0,
    val extensions: String = "",
    val source: String,
    val destination: String? = null,
    val problem: DraftProblem? = null,
)

sealed interface DraftProblem {
    data object NoType : DraftProblem
    data object NoDestination : DraftProblem
    data object SameFolder : DraftProblem

    /** Another line already takes these from the same folder. */
    data class Taken(val extensions: List<String>) : DraftProblem
}

enum class TidyFolder { Source, Destination, Vault }

/** The tidy page: the saved lines with what each would move now, and the editing of one line. */
class TidyViewModel(
    private val store: TidyRuleStore,
    volumes: VolumeSource,
    source: FileSource,
    private val defaultSource: String,
    /** Outlives the page: a save or a delete must finish even if it is left. */
    private val operationScope: CoroutineScope,
    io: CoroutineDispatcher,
    makeFolder: suspend (File, String) -> CreateFolderResult,
    /** The vault's folder and the name it is shown under; its picker is only asked for once the vault is open. */
    private val vault: StorageRoot? = null,
    private val filesIn: (String) -> List<String> = { dir -> File(dir).listFiles { file -> file.isFile }.orEmpty().map { it.name }.sorted() },
) : ViewModel() {
    private val refreshes = MutableStateFlow(0)

    /** Null while loading. */
    val moves: StateFlow<List<TidyMove>?> = combine(store.rules, refreshes) { rules, _ -> tidyPlan(rules, filesIn) }
        .flowOn(io)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _draft = MutableStateFlow<TidyDraft?>(null)
    val draft: StateFlow<TidyDraft?> = _draft.asStateFlow()

    private var picking = TidyFolder.Destination

    private val pickerModel = FolderPickerModel(
        object : VolumeSource {
            override fun roots(): List<StorageRoot> = if (picking == TidyFolder.Vault) listOfNotNull(vault) else volumes.roots()
        },
        source, viewModelScope, io, makeFolder,
    )
    val picker: StateFlow<PickerState?> = pickerModel.state

    /** The files may have changed since the page was last shown. */
    fun refresh() = refreshes.update { it + 1 }

    fun add() = _draft.update { TidyDraft(source = defaultSource) }

    fun edit(rule: TidyRule) = _draft.update {
        TidyDraft(rule.id, rule.extensions.joinToString(", "), rule.source, rule.destination)
    }

    fun dismiss() = _draft.update { null }

    fun setExtensions(text: String) = _draft.update { it?.copy(extensions = text, problem = null) }

    /** Puts a ready-made group of extensions in the field, or takes it out when it is all there. */
    fun toggleGroup(group: List<String>) = _draft.update { draft ->
        draft ?: return@update null
        val typed = parseExtensions(draft.extensions)
        val next = if (typed.containsAll(group)) typed - group.toSet() else typed + (group - typed.toSet())
        draft.copy(extensions = next.joinToString(", "), problem = null)
    }

    fun save() {
        val draft = _draft.value ?: return
        val extensions = parseExtensions(draft.extensions)
        val destination = draft.destination
        val rules = moves.value.orEmpty().map { it.rule }
        val taken = takenExtensions(rules, extensions, draft.source, editing = draft.id)
        val problem = when {
            extensions.isEmpty() -> DraftProblem.NoType
            destination == null -> DraftProblem.NoDestination
            destination == draft.source -> DraftProblem.SameFolder
            taken.isNotEmpty() -> DraftProblem.Taken(taken)
            else -> null
        }
        if (problem != null || destination == null) {
            _draft.update { it?.copy(problem = problem) }
            return
        }
        _draft.value = null
        operationScope.launch { store.save(TidyRule(draft.id, extensions, draft.source, destination)) }
    }

    fun delete(rule: TidyRule) {
        _draft.value = null
        operationScope.launch { store.delete(rule.id) }
    }

    fun pick(folder: TidyFolder) {
        picking = folder
        pickerModel.open()
    }

    fun browse(folder: File) = pickerModel.openFolder(folder)

    fun pickerStorages() = pickerModel.open()

    fun closePicker() = pickerModel.close()

    /** Nothing of the vault stays on screen once it closes. */
    fun vaultClosed() {
        if (picking == TidyFolder.Vault) pickerModel.close()
    }

    fun createFolder(name: String) = pickerModel.createFolder(name)

    fun clearCreateProblem() = pickerModel.clearCreateProblem()

    /** The folder shown becomes the one asked for. */
    fun choose() {
        val dir = picker.value?.dir ?: return
        _draft.update {
            when (picking) {
                TidyFolder.Source -> it?.copy(source = dir.path, problem = null)
                TidyFolder.Destination, TidyFolder.Vault -> it?.copy(destination = dir.path, problem = null)
            }
        }
        pickerModel.close()
    }
}
