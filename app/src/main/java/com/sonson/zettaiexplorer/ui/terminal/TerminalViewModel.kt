package com.sonson.zettaiexplorer.ui.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.terminal.Shell
import com.sonson.zettaiexplorer.data.terminal.ShellEvent
import com.sonson.zettaiexplorer.domain.CommandHistory
import com.sonson.zettaiexplorer.domain.parseCd
import com.sonson.zettaiexplorer.domain.resolveCd
import com.sonson.zettaiexplorer.domain.stripAnsi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class LineKind { Command, Output, Status }

/** One line of the log; [id] is its stable key in the list. */
data class TerminalLine(val id: Long, val text: String, val kind: LineKind)

data class TerminalState(
    val dir: String,
    val lines: List<TerminalLine> = emptyList(),
    val running: Boolean = false,
)

/**
 * The terminal page: a log of command lines and their output, and the folder the next line runs in. Each line is run alone by [shell];
 * a lone `cd` only moves [TerminalState.dir]. A new page starts in [start]; the log lives as long as this ViewModel (the page).
 */
class TerminalViewModel(
    private val shell: Shell,
    private val start: File,
) : ViewModel() {
    private val _state = MutableStateFlow(TerminalState(dir = start.path))
    val state: StateFlow<TerminalState> = _state.asStateFlow()

    private val history = CommandHistory()
    private var nextId = 0L
    private var job: Job? = null

    fun submit(line: String) {
        val text = line.trim()
        if (text.isEmpty() || _state.value.running) return
        history.add(text)
        val dir = File(_state.value.dir)
        // The full path, not the last name: at the storage root that name is just "0".
        append(LineKind.Command, "${dir.path} $ $text")
        val cd = parseCd(text)
        if (cd != null) {
            val target = resolveCd(cd, dir, start)
            if (target == null) append(LineKind.Output, "cd: ${cd.target}: No such directory") else _state.update { it.copy(dir = target.path) }
            return
        }
        _state.update { it.copy(running = true) }
        job = viewModelScope.launch {
            try {
                shell.run(text, dir).collect { event ->
                    when (event) {
                        is ShellEvent.Output -> append(LineKind.Output, event.lines.map { clip(stripAnsi(it)) })
                        is ShellEvent.Exit -> if (event.code != 0) append(LineKind.Status, "[exit ${event.code}]")
                    }
                }
            } finally {
                // Also when the command was stopped: the page is ready for the next line.
                _state.update { it.copy(running = false) }
            }
        }
    }

    /** The previous command line, for the field, or null when there is none. */
    fun olderCommand(): String? = history.older()

    /** The next command line (empty past the newest), or null when none is being recalled. */
    fun newerCommand(): String? = history.newer()

    /** Stops the running command. */
    fun stop() {
        val running = job?.takeIf { it.isActive } ?: return
        running.cancel()
        append(LineKind.Status, "[stopped]")
    }

    fun clear() {
        _state.update { it.copy(lines = emptyList()) }
    }

    private fun append(kind: LineKind, text: String) = append(kind, listOf(text))

    private fun append(kind: LineKind, texts: List<String>) {
        val added = texts.map { TerminalLine(nextId++, it, kind) }
        _state.update { state -> state.copy(lines = (state.lines + added).takeLast(MaxLines)) }
    }

    override fun onCleared() {
        job?.cancel()
    }

    companion object {
        /** The log keeps the last lines only, so a command that prints for ever cannot fill the memory. */
        const val MaxLines = 5000

        /** One huge line (minified text) would be one huge text layout: it is cut. */
        const val MaxLineLength = 4000

        private fun clip(text: String) = if (text.length > MaxLineLength) text.take(MaxLineLength) + "…" else text
    }
}
