package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.data.files.Progress
import com.sonson.zettaiexplorer.data.images.ImageBatchProcessor
import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs an [ArchiveJob] and keeps the tracker and the job file in step. Shared by the WorkManager worker and by tests, so what is tested is what
 * ships. A stop (the coroutine being cancelled) ends the job cleanly: the extractor or the writer removes what it had made, and the result says
 * [ArchiveEnd.Cancelled].
 */
class ArchiveExecutor(
    private val store: ArchiveJobStore,
    private val tracker: ArchiveTracker,
    private val writer: ZipWriter = ZipWriter(),
    private val images: ImageBatchProcessor? = null,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun run(job: ArchiveJob, onProgress: (Progress) -> Unit = {}): ArchiveResult = withContext(dispatcher) {
        tracker.started(job.kind)
        val stopped = { !isActive }
        val report = { p: Progress ->
            tracker.progress(job.kind, p)
            onProgress(p)
        }
        val result = try {
            when (job.kind) {
                ArchiveKind.Zip -> writer.create(job.sources.map(::File), File(job.destinationParent), job.name, stopped, report)
                ArchiveKind.Extract -> extract(job, stopped, report)
                ArchiveKind.Images -> pictures(job, stopped, report)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A bug or a surprise from the platform must not leave the tracker busy for ever.
            ArchiveResult(job.kind, ArchiveEnd.Failed, null, 0, 0, emptyList())
        }
        store.delete(job.id)
        tracker.finish(result)
        result
    }

    private suspend fun pictures(job: ArchiveJob, stopped: () -> Boolean, report: (Progress) -> Unit): ArchiveResult {
        val processor = images ?: return failed(job)
        return processor.process(job.sources, job.images ?: ImageBatchOptions(), stopped, report)
    }

    private fun extract(job: ArchiveJob, stopped: () -> Boolean, report: (Progress) -> Unit): ArchiveResult {
        val archive = File(job.archive ?: return failed(job))
        val format = archiveFormatOf(archive) ?: return failed(job)
        return ArchiveExtractor(format).extract(archive, job.sources.toSet(), File(job.destinationParent), job.name, stopped, report)
    }

    private fun failed(job: ArchiveJob) = ArchiveResult(job.kind, ArchiveEnd.Unreadable, null, 0, 0, emptyList())
}
