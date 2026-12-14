package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

sealed interface OperationStatus {
    data object Idle : OperationStatus
    data class Running(val mode: ClipboardMode, val progress: Progress) : OperationStatus
}

/** How a background paste ended. */
sealed interface PasteOutcome {
    val mode: ClipboardMode
    data class Finished(override val mode: ClipboardMode, val result: PasteResult) : PasteOutcome
    data class Cancelled(override val mode: ClipboardMode, val done: Int, val total: Int) : PasteOutcome
}

/**
 * What the screens know about the paste running in the background (held by the app container, so any ViewModel sees
 * it). One operation at a time. Outcomes queue up until a screen collects them.
 */
class OperationTracker {
    private val _status = MutableStateFlow<OperationStatus>(OperationStatus.Idle)
    val status: StateFlow<OperationStatus> = _status.asStateFlow()

    private val _outcomes = Channel<PasteOutcome>(Channel.BUFFERED)
    val outcomes: Flow<PasteOutcome> = _outcomes.receiveAsFlow()

    private val _finished = MutableStateFlow(0)

    /** Goes up each time a job ends: [outcomes] has one reader, this has as many as wanted. */
    val finished: StateFlow<Int> = _finished.asStateFlow()

    val busy: Boolean get() = _status.value is OperationStatus.Running

    fun started(mode: ClipboardMode, total: Int, done: Int = 0) {
        _status.value = OperationStatus.Running(mode, Progress(done, total, ""))
    }

    fun progress(mode: ClipboardMode, progress: Progress) {
        _status.value = OperationStatus.Running(mode, progress)
    }

    /** Forgets a running state whose job vanished (nothing to report). */
    fun clear() {
        _status.value = OperationStatus.Idle
    }

    fun finished(outcome: PasteOutcome) {
        _status.value = OperationStatus.Idle
        _finished.value++
        _outcomes.trySend(outcome)
    }
}
