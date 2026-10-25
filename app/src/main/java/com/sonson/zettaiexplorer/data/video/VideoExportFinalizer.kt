package com.sonson.zettaiexplorer.data.video

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.domain.gifFileName
import com.sonson.zettaiexplorer.domain.taggedFileName
import com.sonson.zettaiexplorer.domain.uniqueName
import com.sonson.zettaiexplorer.domain.videoEditedFileName
import java.io.File

sealed interface FinalizeOutcome {
    /** The exported video is now [name]; [replaced] when it took the original's place. */
    data class Saved(val name: String, val replaced: Boolean) : FinalizeOutcome

    data object Failed : FinalizeOutcome
}

/**
 * Puts a finished export where it belongs, never overwriting: a copy gets a free name next to the original and its date, a replacement
 * sends the original to the trash first (and brings it back if the swap fails). [forgetPictures] empties the thumbnails cache, which is keyed
 * by path and so would keep showing the old video's frame.
 */
class VideoExportFinalizer(
    private val operations: FileOperations,
    private val index: MediaIndex,
    private val forgetPictures: () -> Unit = {},
) {
    suspend fun finish(job: VideoExportJob, part: File): FinalizeOutcome {
        val source = File(job.source)
        val folder = source.parentFile ?: return failed(part)
        val fitting = if (job.isGif) gifFileName(source.name) else videoEditedFileName(source.name)
        if (!job.replace) {
            // A copy says what it changed ("clip-cut-2x.mp4"); a free name is found when that one is taken ("clip-cut-2x (1).mp4").
            val name = uniqueName(taggedFileName(fitting, job.nameTags)) { File(folder, it).exists() }
            val target = File(folder, name)
            part.setLastModified(source.lastModified())
            if (!part.renameTo(target)) return failed(part)
            index.rescan(listOf(target.path))
            return FinalizeOutcome.Saved(name, replaced = false)
        }
        val name = if (fitting == source.name) source.name else uniqueName(fitting) { File(folder, it).exists() }
        val target = File(folder, name)
        val trashed = operations.delete(listOf(source.path))
        if (trashed.isEmpty()) return failed(part)
        if (!part.renameTo(target)) {
            operations.restore(trashed)
            return failed(part)
        }
        forgetPictures()
        index.rescan(listOf(source.path, target.path))
        return FinalizeOutcome.Saved(name, replaced = true)
    }

    private fun failed(part: File): FinalizeOutcome {
        part.delete()
        return FinalizeOutcome.Failed
    }
}
