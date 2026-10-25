package com.sonson.zettaiexplorer.data.video

import com.sonson.zettaiexplorer.domain.CropRect
import com.sonson.zettaiexplorer.domain.gifNameTags
import com.sonson.zettaiexplorer.domain.videoNameTags

/**
 * One video export, as plain values so it can travel through WorkManager's input data. [height] is the exported picture's height in pixels
 * (null keeps the source's); [endMs] null means "to the end". With [replace] the finished video takes the original's place and the
 * original goes to the trash, otherwise it is saved next to it under a free name. With [gifFps] above zero the job makes an animated GIF
 * of the part kept (every 1/[gifFps] second, its longer side cut to [gifSide] pixels) instead of a video; a GIF is never a replacement.
 */
data class VideoExportJob(
    val source: String,
    val startMs: Long,
    val endMs: Long?,
    val muted: Boolean,
    val height: Int?,
    val replace: Boolean,
    val gifFps: Int = 0,
    val gifSide: Int = 0,
    /** How fast the video plays: 1 as filmed, 2 twice as fast, 0.5 half as fast. */
    val speed: Float = 1f,
    /** With [height], the exact size of the exported picture (both even); the crop is taken first. */
    val width: Int? = null,
    val crop: CropRect = CropRect.Full,
) {
    val isGif: Boolean get() = gifFps > 0

    /** The part of the video is cut (it starts later or ends earlier). */
    val isCut: Boolean get() = startMs > 0L || endMs != null

    /** What this job changes, as the tags of a copy's name ("cut", "2x", "540p"...). */
    val nameTags: List<String>
        get() = if (isGif) gifNameTags(isCut, gifFps, gifSide) else videoNameTags(isCut, crop != CropRect.Full, speed, muted, height)
}

/** Starts an export that outlives the screen. Production uses WorkManager (`work/WorkVideoExporter`). */
interface VideoExportStarter {
    fun start(job: VideoExportJob)

    /** Stops the export whose work has this [id] (waiting or running). */
    fun cancel(id: String)
}
