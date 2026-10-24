package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Test stand-in for the WorkManager runner: same executor, same job store, no Android. */
class InProcessPasteRunner(
    private val executor: PasteExecutor,
    private val store: PasteJobStore,
    private val tracker: OperationTracker,
) : PasteRunner {
    private var running: Job? = null

    override fun start(job: PasteJob) {
        store.save(job)
        tracker.started(job.mode, job.paths.size)
        running = CoroutineScope(Dispatchers.Unconfined).launch {
            try {
                executor.run(job)
            } catch (_: CancellationException) {
                // the executor already reported the cancellation
            }
        }
    }

    override fun cancel() {
        running?.cancel()
    }
}
