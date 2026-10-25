package com.sonson.zettaiexplorer.data.video

/**
 * One video export, as plain values so it can travel through WorkManager's input data. [height] is the exported picture's height in pixels
 * (null keeps the source's); [endMs] null means "to the end". With [replace] the finished video takes the original's place and the
 * original goes to the trash, otherwise it is saved next to it under a free name.
 */
data class VideoExportJob(
    val source: String,
    val startMs: Long,
    val endMs: Long?,
    val muted: Boolean,
    val height: Int?,
    val replace: Boolean,
)

/** Starts an export that outlives the screen. Production uses WorkManager (`work/WorkVideoExporter`). */
interface VideoExportStarter {
    fun start(job: VideoExportJob)
}
