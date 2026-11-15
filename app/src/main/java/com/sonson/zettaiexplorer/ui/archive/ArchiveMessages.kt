package com.sonson.zettaiexplorer.ui.archive

import android.content.Context
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.archive.ArchiveEnd
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveResult
import java.io.File

/** What to tell the user about how an archive job ended (the snackbars and the notification share it). */
fun archiveMessage(context: Context, result: ArchiveResult): String = when (result.end) {
    ArchiveEnd.Completed -> {
        val output = File(result.output.orEmpty())
        val main = when (result.kind) {
            ArchiveKind.Extract -> context.resources.getQuantityString(R.plurals.archive_extracted, result.done, result.done, output.name)
            ArchiveKind.Zip -> context.getString(R.string.archive_zipped, output.name)
            ArchiveKind.Images -> context.resources.getQuantityString(R.plurals.archive_images_done, result.done, result.done)
        }
        if (result.failures.isEmpty()) {
            main
        } else {
            main + " · " + context.resources.getQuantityString(R.plurals.archive_skipped, result.failures.size, result.failures.size)
        }
    }
    ArchiveEnd.Cancelled ->
        if (result.kind == ArchiveKind.Images) context.getString(R.string.archive_images_stopped, result.done, result.total) else context.getString(R.string.archive_cancelled)
    ArchiveEnd.NoSpace -> context.getString(R.string.archive_no_space)
    ArchiveEnd.Unreadable -> context.getString(R.string.archive_unreadable)
    ArchiveEnd.Failed -> context.getString(R.string.archive_failed)
}
