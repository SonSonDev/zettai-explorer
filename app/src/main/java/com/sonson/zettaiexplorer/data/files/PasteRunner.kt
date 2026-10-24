package com.sonson.zettaiexplorer.data.files

/**
 * Starts a paste that outlives the screen. Production uses WorkManager (`work/WorkPasteRunner`); tests run the job
 * in-process. [start] must mark the tracker as busy before returning, so a second tap cannot start a second paste.
 */
interface PasteRunner {
    fun start(job: PasteJob)

    /** Stops the running paste, if any. */
    fun cancel()
}
