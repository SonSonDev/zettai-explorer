package com.sonson.zettaiexplorer.data.archive

/**
 * Starts an archive job that outlives the screen. Production uses WorkManager (`work/WorkArchiveRunner`). [start] marks the tracker busy before
 * returning, so a second tap cannot start a second job.
 */
interface ArchiveRunner {
    fun start(job: ArchiveJob)

    /** Stops the running job, if any. */
    fun cancel()
}
