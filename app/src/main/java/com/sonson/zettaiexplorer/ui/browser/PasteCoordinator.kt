package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.Clipboard
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteJob
import com.sonson.zettaiexplorer.data.files.PasteOutcome
import com.sonson.zettaiexplorer.data.files.PasteRunner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * The "Paste here" flow of the explorer, split from the ViewModel: settle the name clashes with the user, hand the job to
 * the runner (WorkManager), and turn the outcome into a message and a reload. It shares the ViewModel's [state] and [events].
 */
internal class PasteCoordinator(
    private val state: MutableStateFlow<BrowserState>,
    private val events: Channel<BrowserEvent>,
    private val operations: FileOperations,
    private val runner: PasteRunner,
    private val tracker: OperationTracker,
    private val scope: CoroutineScope,
    private val canPaste: (BrowserState) -> Boolean,
    private val reload: () -> Unit,
) {
    private var start: Job? = null

    init {
        scope.launch { tracker.outcomes.collect(::onOutcome) }
    }

    /**
     * Settles every name clash with the user first (a background paste cannot ask), then hands the job to the runner.
     * Nothing starts if the screen goes away while a question is open.
     */
    fun paste() {
        val current = state.value
        val clipboard = current.clipboard ?: return
        if (!canPaste(current)) return
        pasteInto(clipboard, current.dir)
    }

    /**
     * The same flow for a destination that is not the folder being browsed (a sort rule): the folder is created if it is
     * missing, then the clashes are settled and the job started. Does nothing while another operation runs.
     */
    fun pasteInto(clipboard: Clipboard, destination: File) {
        if (tracker.busy || start?.isActive == true) return
        start = scope.launch {
            if (!operations.ensureFolder(destination)) {
                events.send(BrowserEvent.DestinationUnavailable(destination.path))
                return@launch
            }
            val decisions = linkedMapOf<String, ConflictChoice>()
            var forAll: ConflictChoice? = null
            val clashes = operations.findConflicts(clipboard, destination)
            for ((index, name) in clashes.withIndex()) {
                val choice = forAll ?: ask(name, clipboard, destination, others = clashes.size - index - 1).let { decision ->
                    if (decision.applyToAll) forAll = decision.choice
                    decision.choice
                }
                decisions[name] = choice
            }
            runner.start(PasteJob(UUID.randomUUID().toString(), clipboard.mode, destination.path, clipboard.paths, decisions))
        }
    }

    /**
     * Moves each file into its own folder, made if missing, as one background job (the tidy page). Nothing is asked: a name
     * already taken keeps both. Does nothing while another operation runs.
     */
    fun moveEach(moves: Map<String, File>) {
        if (moves.isEmpty() || tracker.busy || start?.isActive == true) return
        start = scope.launch {
            moves.values.distinct().forEach { folder ->
                if (!operations.ensureFolder(folder)) {
                    events.send(BrowserEvent.DestinationUnavailable(folder.path))
                    return@launch
                }
            }
            val into = moves.mapValues { it.value.path }
            runner.start(PasteJob(UUID.randomUUID().toString(), ClipboardMode.Cut, into.values.first(), moves.keys.toList(), into = into))
        }
    }

    fun cancel() = runner.cancel()

    fun resolveConflict(decision: ConflictDecision) {
        state.value.conflict?.reply?.complete(decision)
    }

    private suspend fun ask(name: String, clipboard: Clipboard, destination: File, others: Int): ConflictDecision {
        val existing = operations.facts(File(destination, name).path)
        val incoming = clipboard.paths.firstOrNull { File(it).name == name }?.let { operations.facts(it) }
        val reply = CompletableDeferred<ConflictDecision>()
        state.update { it.copy(conflict = ConflictPrompt(name, reply, existing, incoming, others)) }
        return try {
            reply.await()
        } finally {
            state.update { it.copy(conflict = null) }
        }
    }

    private suspend fun onOutcome(outcome: PasteOutcome) {
        // After a move the files are gone from their old place, so the clipboard is spent; after a copy it stays.
        if (outcome.mode == ClipboardMode.Cut) state.update { it.copy(clipboard = null) }
        events.send(
            when (outcome) {
                is PasteOutcome.Finished -> BrowserEvent.Pasted(outcome.mode, outcome.result)
                is PasteOutcome.Cancelled -> BrowserEvent.PasteCancelled(outcome.done, outcome.total)
            },
        )
        reload()
    }
}
