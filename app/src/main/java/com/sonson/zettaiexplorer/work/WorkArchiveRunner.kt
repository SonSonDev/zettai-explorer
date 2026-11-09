package com.sonson.zettaiexplorer.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sonson.zettaiexplorer.data.archive.ArchiveJob
import com.sonson.zettaiexplorer.data.archive.ArchiveJobStore
import com.sonson.zettaiexplorer.data.archive.ArchiveRunner
import com.sonson.zettaiexplorer.data.archive.ArchiveTracker

private const val UniqueWorkName = "archive"

/** Hands an [ArchiveJob] to WorkManager: it survives the screen. */
class WorkArchiveRunner(
    context: Context,
    private val store: ArchiveJobStore,
    private val tracker: ArchiveTracker,
) : ArchiveRunner {
    private val workManager = WorkManager.getInstance(context)

    override fun start(job: ArchiveJob) {
        store.save(job)
        tracker.started(job.kind)
        val request = OneTimeWorkRequestBuilder<ArchiveWorker>()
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
