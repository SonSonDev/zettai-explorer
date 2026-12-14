package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs a [PasteJob] and keeps the tracker and the job files in step. Shared by the WorkManager worker and by tests, so
 * what is tested is what ships. [onProgress] is for extras such as the notification.
 */
class PasteExecutor(
    private val operations: FileOperations,
    private val store: PasteJobStore,
    private val tracker: OperationTracker,
) {
    /** Resumes at item [alreadyDone] (non-zero only after a process death). Rethrows cancellation after cleaning up. */
    suspend fun run(job: PasteJob, alreadyDone: Int = 0, onProgress: (Progress) -> Unit = {}): PasteOutcome {
        val total = job.paths.size
        var finishedItems = alreadyDone
        tracker.started(job.mode, total, alreadyDone)
        try {
            val result = operations.paste(
                clipboard = Clipboard(job.paths.drop(alreadyDone), job.mode),
                destination = File(job.destination),
                decisions = job.decisions,
                resuming = alreadyDone > 0,
                into = job.into.mapValues { File(it.value) },
            ) { step ->
                finishedItems = alreadyDone + step.done
                val overall = Progress(finishedItems, total, step.current)
                store.saveDone(job.id, finishedItems)
                tracker.progress(job.mode, overall)
                onProgress(overall)
            }
            return PasteOutcome.Finished(job.mode, result).also { end(job, it) }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { end(job, PasteOutcome.Cancelled(job.mode, finishedItems, total)) }
            throw e
        }
    }

    private fun end(job: PasteJob, outcome: PasteOutcome) {
        store.delete(job.id)
        tracker.finished(outcome)
    }
}
