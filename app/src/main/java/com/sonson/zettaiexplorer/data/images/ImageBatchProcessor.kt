package com.sonson.zettaiexplorer.data.images

import com.sonson.zettaiexplorer.data.archive.ArchiveEnd
import com.sonson.zettaiexplorer.data.archive.ArchiveFailure
import com.sonson.zettaiexplorer.data.archive.ArchiveItemFailure
import com.sonson.zettaiexplorer.data.archive.ArchiveKind
import com.sonson.zettaiexplorer.data.archive.ArchiveResult
import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import com.sonson.zettaiexplorer.domain.uniqueName
import java.io.File

/**
 * Writes a copy of each picture with the batch's [ImageBatchOptions], next to the original, which is never touched or replaced. The copy is the
 * image editor's (`ImageEditing.save`: written under a hidden ".part" name and renamed, the date kept so it lies beside the original). A picture
 * that cannot be read or written is left out and named in the result; the others go on. A stop is honoured between pictures: the one in hand
 * is finished first, and what was already written stays.
 */
class ImageBatchProcessor(private val editor: ImageEditing) {
    suspend fun process(
        sources: List<String>,
        options: ImageBatchOptions,
        isCancelled: () -> Boolean = { false },
        onProgress: (Progress) -> Unit = {},
    ): ArchiveResult {
        val failures = mutableListOf<ArchiveItemFailure>()
        var firstOutput: String? = null
        var done = 0
        val edit = options.edit()
        for ((index, path) in sources.withIndex()) {
            if (isCancelled()) return result(ArchiveEnd.Cancelled, firstOutput, done, sources.size, failures)
            val source = File(path)
            onProgress(Progress(index, sources.size, source.name))
            val folder = source.parentFile
            if (folder == null || !source.isFile) {
                failures += ArchiveItemFailure(path, ArchiveFailure.Unreadable)
                continue
            }
            val format = options.formatFor(source.name)
            val target = File(folder, uniqueName(options.resultName(source.name)) { File(folder, it).exists() })
            when (val outcome = editor.save(source, edit, format, target, keepDate = true, withLocation = !options.dropsLocation(source.name))) {
                SaveOutcome.Saved -> {
                    done++
                    if (firstOutput == null) firstOutput = target.path
                }
                is SaveOutcome.Failed -> failures += ArchiveItemFailure(
                    path,
                    if (outcome.reason == SaveFailure.Unreadable) ArchiveFailure.Unreadable else ArchiveFailure.WriteFailed,
                )
            }
        }
        onProgress(Progress(sources.size, sources.size, ""))
        val end = if (done == 0 && sources.isNotEmpty()) ArchiveEnd.Failed else ArchiveEnd.Completed
        return result(end, firstOutput, done, sources.size, failures)
    }

    private fun result(end: ArchiveEnd, output: String?, done: Int, total: Int, failures: List<ArchiveItemFailure>) =
        ArchiveResult(ArchiveKind.Images, end, output, done, total, failures)
}
