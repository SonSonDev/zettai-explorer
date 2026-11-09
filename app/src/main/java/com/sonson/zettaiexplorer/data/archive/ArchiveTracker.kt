package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.data.files.Progress
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface ArchiveStatus {
    data object Idle : ArchiveStatus
    data class Running(val kind: ArchiveKind, val progress: Progress) : ArchiveStatus
}

/**
 * What the screens know about the archive job running in the background (held by the app container, so any ViewModel sees it). One job at a
 * time. [finished] is a broadcast, not a queue: every screen that is listening hears it, one that is not misses it (the notification covers that).
 */
class ArchiveTracker {
    private val _status = MutableStateFlow<ArchiveStatus>(ArchiveStatus.Idle)
    val status: StateFlow<ArchiveStatus> = _status.asStateFlow()

    private val _finished = MutableSharedFlow<ArchiveResult>(extraBufferCapacity = 8)
    val finished: SharedFlow<ArchiveResult> = _finished.asSharedFlow()

    val busy: Boolean get() = _status.value is ArchiveStatus.Running

    fun started(kind: ArchiveKind) {
        _status.value = ArchiveStatus.Running(kind, Progress(0, 0, ""))
    }

    fun progress(kind: ArchiveKind, progress: Progress) {
        _status.value = ArchiveStatus.Running(kind, progress)
    }

    /** Forgets a running state whose job vanished (nothing to report). */
    fun clear() {
        _status.value = ArchiveStatus.Idle
    }

    fun finish(result: ArchiveResult) {
        _status.value = ArchiveStatus.Idle
        _finished.tryEmit(result)
    }
}
