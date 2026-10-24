package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.checkName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The rename dialog flow, split from the ViewModel: one file at a time, never overwriting (see [FileOperations.rename]). */
internal class RenameCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val reload: () -> Unit,
) {
    fun request() {
        val path = state.value.selection.singleOrNull() ?: return
        val name = File(path).name
        state.update { it.copy(rename = RenamePrompt(path, name, name)) }
    }

    fun setText(text: String) = state.update { current ->
        val prompt = current.rename ?: return@update current
        val problem = checkName(text.trim(), prompt.originalName)
        // "Unchanged" needs no message: the confirm button is simply disabled.
        current.copy(rename = prompt.copy(name = text, problem = problem.takeUnless { it == NameProblem.Unchanged }))
    }

    fun dismiss() = state.update { it.copy(rename = null) }

    fun confirm() {
        val prompt = state.value.rename ?: return
        val newName = prompt.name.trim()
        if (checkName(newName, prompt.originalName) != null) return
        operationScope.launch {
            when (val result = operations.rename(prompt.path, newName)) {
                is RenameResult.Renamed -> {
                    state.update { it.copy(rename = null, selection = emptySet()) }
                    reload()
                }
                is RenameResult.Invalid ->
                    state.update { current -> current.copy(rename = current.rename?.copy(problem = result.problem)) }
                RenameResult.SourceMissing, RenameResult.Failed -> {
                    state.update { it.copy(rename = null) }
                    events.send(BrowserEvent.RenameFailed)
                    reload()
                }
            }
        }
    }
}
