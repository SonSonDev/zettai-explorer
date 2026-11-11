package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.domain.GoToInput
import com.sonson.zettaiexplorer.domain.resolveGoToPath
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The "Go to path" dialog flow: checks the typed path against the mounted storages, then opens the folder or says what is wrong. */
internal class GoToPathCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val open: (File) -> Unit,
) {
    fun request() = state.update { it.copy(goTo = GoToPrompt()) }

    fun setText(text: String) = state.update { current -> current.copy(goTo = current.goTo?.copy(text = text, problem = null)) }

    fun dismiss() = state.update { it.copy(goTo = null) }

    fun confirm() {
        val typed = state.value.goTo?.text ?: return
        val roots = state.value.roots.map { it.dir }
        val base = state.value.root
        scope.launch {
            val input = withContext(io) { resolveGoToPath(typed, roots, base) }
            when (input) {
                is GoToInput.Ok -> {
                    state.update { it.copy(goTo = null) }
                    open(input.folder)
                }
                GoToInput.Empty -> Unit
                GoToInput.Invalid -> fail(GoToProblem.Invalid)
                GoToInput.Outside -> fail(GoToProblem.Outside)
                GoToInput.NotAFolder -> fail(GoToProblem.NotAFolder)
            }
        }
    }

    private fun fail(problem: GoToProblem) = state.update { current -> current.copy(goTo = current.goTo?.copy(problem = problem)) }
}
