package com.sonson.zettaiexplorer.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.rules.RulePreview
import com.sonson.zettaiexplorer.data.rules.RuleRunner
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.domain.SortRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the preview dialog shows: the search still running, or what a run would move. */
sealed interface RunPreview {
    data class Loading(val rule: SortRule) : RunPreview
    data class Ready(val preview: RulePreview) : RunPreview
}

data class RulesState(
    /** Null while loading. */
    val rules: List<SortRule>? = null,
    val preview: RunPreview? = null,
    /** The rule the user is about to delete. */
    val confirmDelete: SortRule? = null,
)

/**
 * The saved sort rules. Running a rule only computes a preview here; the move itself is the explorer's paste, started by the
 * screen's caller once the user confirms, so conflicts, progress and cancel behave as for any paste.
 */
class RulesViewModel(
    private val store: RuleStore,
    private val runner: RuleRunner,
    private val volumes: VolumeSource,
    private val tracker: OperationTracker,
    private val operationScope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    private val _state = MutableStateFlow(RulesState())
    val state: StateFlow<RulesState> = _state.asStateFlow()

    private var previewJob: Job? = null

    init {
        viewModelScope.launch { store.rules.collect { rules -> _state.update { it.copy(rules = rules) } } }
    }

    /** Another paste or move is running: a second one would have to wait, so the confirm button stays off. */
    val busy: Boolean get() = tracker.busy

    fun preview(rule: SortRule) {
        previewJob?.cancel()
        _state.update { it.copy(preview = RunPreview.Loading(rule)) }
        previewJob = viewModelScope.launch {
            val roots = withContext(io) { volumes.roots() }.map { it.dir }
            val result = runner.preview(rule, roots)
            _state.update { it.copy(preview = RunPreview.Ready(result)) }
        }
    }

    fun dismissPreview() {
        previewJob?.cancel()
        _state.update { it.copy(preview = null) }
    }

    fun askDelete(rule: SortRule) = _state.update { it.copy(confirmDelete = rule) }

    fun dismissDelete() = _state.update { it.copy(confirmDelete = null) }

    fun confirmDelete() {
        val rule = _state.value.confirmDelete ?: return
        _state.update { it.copy(confirmDelete = null) }
        operationScope.launch { store.delete(rule.id) }
    }
}
