package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.sonson.zettaiexplorer.ZettaiExplorerApp
import com.sonson.zettaiexplorer.data.archive.ArchiveEnd
import com.sonson.zettaiexplorer.data.archive.ArchiveKind

/** Runs the stored archive job (an extraction or a zip) in a foreground service. All the logic lives in `ArchiveExecutor`; this is only glue. */
class ArchiveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val container get() = (applicationContext as ZettaiExplorerApp).container

    // Used by WorkManager when it has to start the service itself (expedited work), before the job is read.
    override suspend fun getForegroundInfo(): ForegroundInfo =
        OperationNotifier(applicationContext).archiveForeground(id, ArchiveKind.Extract, null)

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KeyJobId) ?: return Result.failure()
        val job = container.archiveJobStore.load(jobId) ?: run {
            container.archiveTracker.clear() // the job file is gone: nothing to run, nothing to show
            return Result.failure()
        }
        val notifier = OperationNotifier(applicationContext)
        setForeground(notifier.archiveForeground(id, job.kind, null))
        var lastUpdate = 0L
        val result = container.archiveExecutor.run(job) { progress ->
            val now = System.currentTimeMillis()
            if (now - lastUpdate >= NotificationThrottleMillis) {
                lastUpdate = now
                notifier.updateArchiveProgress(id, job.kind, progress)
            }
        }
        if (result.end != ArchiveEnd.Cancelled) notifier.archiveFinished(result)
        return Result.success()
    }

    private companion object {
        const val NotificationThrottleMillis = 500L
    }
}
