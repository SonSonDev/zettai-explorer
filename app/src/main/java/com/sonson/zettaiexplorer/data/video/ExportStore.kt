package com.sonson.zettaiexplorer.data.video

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

enum class ExportKind { Video, Gif }

/** Waiting for its turn, being made, or over: made, failed, or stopped by the user. */
enum class ExportStatus {
    Waiting,
    Running,
    Done,
    Failed,
    Cancelled,
    ;

    val isOver: Boolean get() = this == Done || this == Failed || this == Cancelled
}

/**
 * One video export or GIF creation, as the list of exports shows it. [id] is the WorkManager id of its work, so a running one can be
 * stopped. [output] is the finished file (the same path as [source] when it replaced the original).
 */
@Serializable
data class ExportEntry(
    val id: String,
    val kind: ExportKind,
    val source: String,
    val status: ExportStatus,
    val percent: Int = 0,
    val output: String? = null,
    val replaced: Boolean = false,
    val startedAt: Long,
    val finishedAt: Long? = null,
    /** Why it failed, as the exporter said it (for the list, not for translation). */
    val error: String? = null,
)

/** The ids of the exports that are done: when a new one appears in it, a file has just been written. */
fun List<ExportEntry>.doneIds(): Set<String> = filter { it.status == ExportStatus.Done }.mapTo(mutableSetOf()) { it.id }

/**
 * The exports of the video and GIF editors, newest first, kept in a JSON file of the app's private files so the list survives the app
 * being closed. A change of status is written at once; the percentage of a running one only lives in memory (it is worthless after a restart,
 * and writing it twice a second would be a waste). At most [MaxKept] finished ones are kept.
 */
class ExportStore(private val file: File, private val clock: () -> Long = System::currentTimeMillis) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _items = MutableStateFlow(read())

    val items: StateFlow<List<ExportEntry>> = _items.asStateFlow()

    /** A export was asked for and waits for its turn (also used when a restarted work reports itself again). */
    fun queued(id: String, kind: ExportKind, source: String) {
        _items.update { list ->
            if (list.any { it.id == id }) list
            else listOf(ExportEntry(id, kind, source, ExportStatus.Waiting, startedAt = clock())) + list
        }
        save()
    }

    /** Its turn has come. */
    fun running(id: String, kind: ExportKind, source: String) {
        queued(id, kind, source)
        change(id) { it.copy(status = ExportStatus.Running, percent = 0) }
        save()
    }

    /** Memory only: see the class comment. */
    fun progress(id: String, percent: Int) {
        change(id) { if (it.status == ExportStatus.Running) it.copy(percent = percent.coerceIn(0, 100)) else it }
    }

    fun done(id: String, output: String, replaced: Boolean) {
        change(id) { it.copy(status = ExportStatus.Done, percent = 100, output = output, replaced = replaced, finishedAt = clock()) }
        finish()
    }

    fun failed(id: String, error: String? = null) {
        change(id) { it.copy(status = ExportStatus.Failed, error = error, finishedAt = clock()) }
        finish()
    }

    /** Stops it, unless it is already over (a cancel that comes after the end changes nothing). */
    fun cancelled(id: String) {
        change(id) { if (it.status.isOver) it else it.copy(status = ExportStatus.Cancelled, finishedAt = clock()) }
        finish()
    }

    /** Takes every finished one (made, failed or stopped) off the list; the ones waiting or running stay. */
    fun clearFinished() {
        _items.update { list -> list.filterNot { it.status.isOver } }
        save()
    }

    private fun change(id: String, update: (ExportEntry) -> ExportEntry) {
        _items.update { list -> list.map { if (it.id == id) update(it) else it } }
    }

    private fun finish() {
        _items.update { list ->
            // The oldest finished ones go first when there are too many.
            val finished = list.filter { it.status.isOver }
            if (finished.size <= MaxKept) list else list - finished.drop(MaxKept).toSet()
        }
        save()
    }

    private fun read(): List<ExportEntry> = try {
        if (file.exists()) json.decodeFromString(ListSerializer(ExportEntry.serializer()), file.readText()) else emptyList()
    } catch (_: Exception) {
        // A damaged file is only a lost history.
        emptyList()
    }

    @Synchronized
    private fun save() {
        try {
            val part = File(file.parentFile, file.name + ".part")
            part.writeText(json.encodeToString(ListSerializer(ExportEntry.serializer()), _items.value))
            if (!part.renameTo(file)) {
                file.delete()
                part.renameTo(file)
            }
        } catch (_: Exception) {
            // The list still works from memory.
        }
    }

    companion object {
        const val MaxKept = 50
    }
}
