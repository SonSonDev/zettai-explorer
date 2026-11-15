package com.sonson.zettaiexplorer.data.archive

import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Everything a background archive job needs, so it can run without the screen that started it. An [ArchiveKind.Extract] job reads [archive] and
 * extracts [sources] (paths inside it, empty = all) into a new folder [name] in [destinationParent]. A [ArchiveKind.Zip] job zips the files
 * and folders [sources] into a new file [name] in [destinationParent]. An [ArchiveKind.Images] job writes a copy of each picture of [sources] next
 * to it with [images] ([destinationParent] and [name] are unused).
 */
@Serializable
data class ArchiveJob(
    val id: String,
    val kind: ArchiveKind,
    val destinationParent: String,
    val name: String,
    val sources: List<String>,
    val archive: String? = null,
    val images: ImageBatchOptions? = null,
)

/** Jobs on disk (`<id>.json`, written atomically), so the worker can read what the screen asked for. */
class ArchiveJobStore(private val dir: File) {
    private val json = Json { ignoreUnknownKeys = true }

    fun save(job: ArchiveJob) {
        dir.mkdirs()
        val temp = File(dir, "${job.id}.json.tmp")
        temp.writeText(json.encodeToString(ArchiveJob.serializer(), job))
        check(temp.renameTo(File(dir, "${job.id}.json"))) { "cannot store job ${job.id}" }
    }

    fun load(id: String): ArchiveJob? = try {
        File(dir, "$id.json").takeIf { it.isFile }?.let { json.decodeFromString(ArchiveJob.serializer(), it.readText()) }
    } catch (_: IllegalArgumentException) {
        null
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        File(dir, "$id.json.tmp").delete()
    }
}
