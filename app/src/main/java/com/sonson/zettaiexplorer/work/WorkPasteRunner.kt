package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteJob
import com.sonson.zettaiexplorer.data.files.PasteJobStore
import com.sonson.zettaiexplorer.data.files.PasteRunner

internal const val KeyJobId = "jobId"
private const val UniqueWorkName = "paste"

/** Hands a [PasteJob] to WorkManager: it survives the screen, and is resumed if the process is killed. */
class WorkPasteRunner(
    context: Context,
    private val store: PasteJobStore,
    private val tracker: OperationTracker,
) : PasteRunner {
    private val workManager = WorkManager.getInstance(context)

    override fun start(job: PasteJob) {
        store.save(job)
        tracker.started(job.mode, job.paths.size)
        val request = OneTimeWorkRequestBuilder<PasteWorker>()
            .setInputData(workDataOf(KeyJobId to job.id))
            // A foreground service needs the app to be visible to start; expedited asks to begin right away.
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        workManager.enqueueUniqueWork(UniqueWorkName, ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel() {
        workManager.cancelUniqueWork(UniqueWorkName)
    }
}
