package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.PasteOutcome

/** Runs the stored paste job in a foreground service. All the logic lives in `PasteExecutor`; this is only glue. */
class PasteWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as ZettaiExplorerApp).container

    // Used by WorkManager when it has to start the service itself (expedited work), before the job is read.
    override suspend fun getForegroundInfo(): ForegroundInfo =
        OperationNotifier(applicationContext).foreground(id, ClipboardMode.Copy, null)

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KeyJobId) ?: return Result.failure()
        val (job, alreadyDone) = container.pasteJobStore.load(jobId) ?: run {
            container.operationTracker.clear() // the job file is gone: nothing to run, nothing to show
            return Result.failure()
        }
        val notifier = OperationNotifier(applicationContext)
        setForeground(notifier.foreground(id, job.mode, null))
        var lastUpdate = 0L
        // The names of the vault's files stay out of the notification shade.
        val private = (job.paths + job.destination + job.into.values).any(container.vault::holds)
        val outcome = container.pasteExecutor.run(job, alreadyDone) { progress ->
            val now = System.currentTimeMillis()
            if (now - lastUpdate >= NotificationThrottleMillis) {
                lastUpdate = now
                notifier.updateProgress(id, job.mode, if (private) progress.copy(current = "") else progress)
            }
        }
        if (outcome is PasteOutcome.Finished) notifier.finished(outcome)
        return Result.success()
    }

    private companion object {
        const val NotificationThrottleMillis = 500L
    }
}
