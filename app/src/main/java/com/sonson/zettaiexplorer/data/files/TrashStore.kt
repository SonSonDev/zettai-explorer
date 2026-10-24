package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.uniqueName
import java.io.File

/** An item moved to the trash; enough to put it back where it came from. */
data class TrashedItem(val id: String, val originalPath: String, val name: String)

/** What the trash screen shows for one item. [storedPath] is where the data lives now (thumbnails read from it). */
data class TrashEntry(
    val id: String,
    val name: String,
    val originalPath: String,
    val storedPath: String,
    val trashedAtMillis: Long,
    val sizeBytes: Long,
    val isDirectory: Boolean,
) {
    fun toItem() = TrashedItem(id, originalPath, name)
}

/**
 * Internal trash: each item lives in `<trashRoot>/<id>/<name>` next to an `origin.txt` holding its original path;
 * the id starts with the time it was trashed. The origin is written before the move, so an interrupted move never
 * loses track of where a file came from. Same-volume moves are instant renames.
 */
class TrashStore(
    private val trashRoot: File,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Source of item ids; the volume-wide trash shares one so ids never collide between volumes. */
    nextId: (() -> String)? = null,
) {
    private var counter = 0
    private val newId: () -> String = nextId ?: { "${clock()}-${counter++}" }

    /** Moves [files] to the trash; files that could not be moved are left in place and omitted from the result. */
    fun trash(files: List<File>): List<TrashedItem> = files.mapNotNull { file ->
        if (!file.exists()) return@mapNotNull null
        val id = newId()
        val folder = File(trashRoot, id)
        if (!folder.mkdirs()) return@mapNotNull null
        File(folder, ORIGIN_FILE).writeText(file.path)
        if (moveTree(file, File(folder, file.name)) == MoveOutcome.Moved) {
            TrashedItem(id, file.path, file.name)
        } else {
            folder.deleteRecursively()
            null
        }
    }

    /** Everything in the trash, most recently trashed first. Half-written folders (no stored item) are skipped. */
    fun list(): List<TrashEntry> = trashRoot.listFiles { f -> f.isDirectory }.orEmpty()
        .mapNotNull { folder -> entryOf(folder) }
        .sortedByDescending { it.trashedAtMillis }

    /**
     * Puts [items] back at their original path (creating missing folders). If something is there now, the restored
     * item gets a free "name (1)" instead. Returns the items that were restored.
     */
    fun restore(items: List<TrashedItem>): List<TrashedItem> = items.filter { item ->
        val folder = File(trashRoot, item.id)
        val stored = File(folder, item.name)
        if (!stored.exists()) return@filter false
        val original = File(item.originalPath)
        val parent = original.parentFile ?: return@filter false
        parent.mkdirs()
        val target = File(parent, uniqueName(original.name) { File(parent, it).exists() })
        (moveTree(stored, target) == MoveOutcome.Moved).also { if (it) folder.deleteRecursively() }
    }

    /** Permanently deletes the items with these ids. Returns how many were deleted. */
    fun deleteForever(ids: Collection<String>): Int = ids.count { id ->
        val folder = File(trashRoot, id)
        // Never follow an id that tries to leave the trash folder.
        folder.parentFile == trashRoot && folder.exists() && folder.deleteRecursively()
    }

    /** Permanently deletes everything. Returns how many items were deleted. */
    fun empty(): Int = deleteForever(trashRoot.listFiles { f -> f.isDirectory }.orEmpty().map { it.name })

    /**
     * Permanently deletes items trashed before [cutoffMillis], and folders left behind by an interrupted trash (they
     * hold only an `origin.txt`; the file itself never left its place). Returns how many items were deleted.
     */
    fun purgeOlderThan(cutoffMillis: Long): Int {
        val folders = trashRoot.listFiles { f -> f.isDirectory }.orEmpty()
        val expired = folders.filter { folder ->
            val hasItem = folder.listFiles().orEmpty().any { it.name != ORIGIN_FILE }
            !hasItem || timestampOf(folder.name) < cutoffMillis
        }
        return deleteForever(expired.map { it.name })
    }

    private fun entryOf(folder: File): TrashEntry? {
        val stored = folder.listFiles().orEmpty().firstOrNull { it.name != ORIGIN_FILE } ?: return null
        val origin = File(folder, ORIGIN_FILE).takeIf { it.isFile }?.readText() ?: return null
        return TrashEntry(
            id = folder.name,
            name = stored.name,
            originalPath = origin,
            storedPath = stored.path,
            trashedAtMillis = timestampOf(folder.name),
            sizeBytes = stored.treeStats().bytes,
            isDirectory = stored.isDirectory,
        )
    }

    private fun timestampOf(id: String): Long = id.substringBefore('-').toLongOrNull() ?: 0L

    private companion object {
        const val ORIGIN_FILE = "origin.txt"
    }
}
