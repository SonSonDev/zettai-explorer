package com.sonson.zettaiexplorer.ui.batchrename

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.domain.BatchItem
import com.sonson.zettaiexplorer.domain.BatchPlan
import com.sonson.zettaiexplorer.domain.BatchScheme
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.NumberStyle
import com.sonson.zettaiexplorer.domain.RenamePart
import com.sonson.zettaiexplorer.domain.planBatchRename
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BatchMode { Replace, Add, Format }

/** What the form holds. Each mode keeps its own fields, so switching back and forth loses nothing (as in the Finder). */
data class BatchForm(
    val mode: BatchMode = BatchMode.Replace,
    val find: String = "",
    val replaceWith: String = "",
    val part: RenamePart = RenamePart.Name,
    val ignoreCase: Boolean = false,
    val addText: String = "",
    val addAtEnd: Boolean = true,
    val formatName: String = "",
    val formatStyle: NumberStyle = NumberStyle.Counter,
    /** Typed digits; read as 0 when empty or too big to matter. */
    val formatStart: String = "1",
    val formatNumberAtEnd: Boolean = true,
)

sealed interface BatchPhase {
    data object Editing : BatchPhase
    data class Applying(val done: Int, val total: Int) : BatchPhase

    /** [failed] are the names left as they were because the rename was refused. */
    data class Done(val renamed: Int, val failed: List<String>) : BatchPhase
}

data class BatchRenameState(
    val form: BatchForm = BatchForm(),
    val plan: BatchPlan = BatchPlan(emptyList()),
    /** The folders are still being read for the names they hold: the plan cannot be trusted yet. */
    val loading: Boolean = true,
    val phase: BatchPhase = BatchPhase.Editing,
) {
    val canApply: Boolean get() = !loading && phase == BatchPhase.Editing && plan.canApply
}

/**
 * Renaming several files and folders at once, in one of three modes (replace text, add text, format with a number or a date) with
 * the whole result shown before anything is touched. The renames themselves are [FileOperations.rename]'s, one after the other, on
 * [operationScope] so they finish even if the screen is closed.
 */
class BatchRenameViewModel(
    entries: List<FileEntry>,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    private val items = entries.map { BatchItem(it.path, it.name, it.isDirectory, it.modifiedMillis) }
    private var existing: Map<String, Set<String>> = emptyMap()

    private val _state = MutableStateFlow(BatchRenameState(plan = planOf(BatchForm())))
    val state: StateFlow<BatchRenameState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // The names each folder holds, lower-cased, to tell a free name from a taken one.
            existing = withContext(io) {
                items.map { it.path.substringBeforeLast('/', "") }.distinct().associateWith { folder ->
                    File(folder).list().orEmpty().mapTo(HashSet()) { it.lowercase() }
                }
            }
            _state.update { it.copy(loading = false, plan = planOf(it.form)) }
        }
    }

    fun edit(change: (BatchForm) -> BatchForm) = _state.update {
        if (it.phase != BatchPhase.Editing) return@update it
        val form = change(it.form)
        it.copy(form = form, plan = planOf(form))
    }

    fun apply() {
        val current = _state.value
        if (!current.canApply) return
        val rows = current.plan.rows.filter { it.changed }
        _state.update { it.copy(phase = BatchPhase.Applying(0, rows.size)) }
        operationScope.launch {
            var renamed = 0
            val failed = mutableListOf<String>()
            rows.forEachIndexed { index, row ->
                when (operations.rename(row.item.path, row.newName)) {
                    is RenameResult.Renamed -> renamed++
                    else -> failed += row.item.name
                }
                _state.update { it.copy(phase = BatchPhase.Applying(index + 1, rows.size)) }
            }
            _state.update { it.copy(phase = BatchPhase.Done(renamed, failed)) }
        }
    }

    private fun planOf(form: BatchForm): BatchPlan = planBatchRename(items, schemeOf(form), existing)

    private fun schemeOf(form: BatchForm): BatchScheme = when (form.mode) {
        BatchMode.Replace -> BatchScheme.Replace(form.find, form.replaceWith, form.part, form.ignoreCase)
        BatchMode.Add -> BatchScheme.AddText(form.addText, form.addAtEnd)
        BatchMode.Format -> BatchScheme.Format(form.formatName, form.formatStyle, form.formatStart.toIntOrNull() ?: 0, form.formatNumberAtEnd)
    }
}
