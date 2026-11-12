package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.CreateFolderResult
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.domain.checkName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The "New folder" dialog flow: creates one folder in the folder being browsed, never touching an existing name. */
internal class NewFolderCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val operations: FileOperations,
    private val operationScope: CoroutineScope,
    private val reload: () -> Unit,
) {
    /** [file] asks for an empty file instead of a folder: same dialog, same name rules, any extension. */
    fun request(file: Boolean = false) {
        // Only a real folder can receive one: not the home, not a list of results.
        if (state.value.home || state.value.inResults) return
        state.update { it.copy(newFolder = NewFolderPrompt(file = file)) }
    }

    fun setText(text: String) = state.update { current ->
        val prompt = current.newFolder ?: return@update current
        current.copy(newFolder = prompt.copy(name = text, problem = checkName(text.trim(), "")))
    }

    fun dismiss() = state.update { it.copy(newFolder = null) }

    fun confirm() {
        val prompt = state.value.newFolder ?: return
        val name = prompt.name.trim()
        if (checkName(name, "") != null) return
        val parent = state.value.dir
        operationScope.launch {
            val result = if (prompt.file) operations.createFile(parent, name) else operations.createFolder(parent, name)
            when (result) {
                is CreateFolderResult.Created -> {
                    state.update { it.copy(newFolder = null) }
                    reload()
                    if (prompt.file) events.send(BrowserEvent.NewFileCreated(result.path))
                }
                is CreateFolderResult.Invalid ->
                    state.update { current -> current.copy(newFolder = current.newFolder?.copy(problem = result.problem)) }
                CreateFolderResult.Failed -> {
                    state.update { it.copy(newFolder = null) }
                    events.send(BrowserEvent.NewFolderFailed)
                }
            }
        }
    }
}
