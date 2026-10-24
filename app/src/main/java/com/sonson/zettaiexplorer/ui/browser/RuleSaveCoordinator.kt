package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.checkDestination
import com.sonson.zettaiexplorer.domain.destinationSteps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The "Save as rule" dialog of a search: a name, and a destination typed relative to the volume being browsed. */
data class RuleDraft(val name: String, val destination: String = "", val problem: NameProblem? = null)

/**
 * Saving the current search as a sort rule, split from the ViewModel. The rule keeps the query, the type of a type view, the
 * folder searched (none in a type view: every volume) and the destination as an absolute path on the browsed volume.
 */
internal class RuleSaveCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val store: RuleStore,
    private val operationScope: CoroutineScope,
) {
    fun open() = state.update { if (it.searchActive) it.copy(ruleDraft = RuleDraft(name = it.query.trim())) else it }

    fun setName(text: String) = state.update { current -> current.copy(ruleDraft = current.ruleDraft?.copy(name = text)) }

    fun setDestination(text: String) = state.update { current ->
        current.copy(ruleDraft = current.ruleDraft?.copy(destination = text, problem = null))
    }

    fun dismiss() = state.update { it.copy(ruleDraft = null) }

    fun confirm() {
        val current = state.value
        val draft = current.ruleDraft ?: return
        val name = draft.name.trim()
        if (name.isEmpty()) return
        val problem = checkDestination(draft.destination)
        if (problem != null) {
            state.update { it.copy(ruleDraft = draft.copy(problem = problem)) }
            return
        }
        val steps = destinationSteps(draft.destination)
        val rule = SortRule(
            name = name,
            query = current.query.trim(),
            type = current.typeFilter,
            scope = if (current.inTypeView) null else current.dir.path,
            destination = steps.fold(current.root) { dir, step -> File(dir, step) }.path,
        )
        state.update { it.copy(ruleDraft = null) }
        operationScope.launch {
            store.add(rule)
            events.send(BrowserEvent.RuleSaved(name))
        }
    }
}
