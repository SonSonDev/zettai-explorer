package com.sonson.zettaiexplorer.data.files

import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * One trash per volume: an item is trashed at `<volume root>/.trash`, on the volume it came from, so trashing stays an
 * instant rename and never copies a big file across volumes. Lists, restores and empties across every mounted volume.
 * [roots] gives the volume roots mounted right now (it is asked each time, so a card that was plugged in is seen).
 * Ids are shared across volumes, so an id alone identifies an item.
 */
class VolumeTrash(
    private val roots: () -> List<File>,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val counter = AtomicInteger()

    private fun storeAt(root: File) =
        TrashStore(File(root, ".trash"), clock, nextId = { "${clock()}-${counter.getAndIncrement()}" })

    private fun rootOf(file: File): File? =
        roots().filter { file.path == it.path || file.path.startsWith(it.path + File.separator) }.maxByOrNull { it.path.length }

    private fun allStores() = roots().map(::storeAt)

    /** Moves [files] to the trash of their own volume. Files outside every volume, or that cannot move, are omitted. */
    fun trash(files: List<File>): List<TrashedItem> =
        files.groupBy { rootOf(it) }.flatMap { (root, group) -> root?.let { storeAt(it).trash(group) }.orEmpty() }

    /** Everything in every trash, most recently trashed first. */
    fun list(): List<TrashEntry> = allStores().flatMap { it.list() }.sortedByDescending { it.trashedAtMillis }

    /** Puts [items] back where they came from; each is looked for in the trash of its original volume. */
    fun restore(items: List<TrashedItem>): List<TrashedItem> =
        items.groupBy { rootOf(File(it.originalPath)) }.flatMap { (root, group) -> root?.let { storeAt(it).restore(group) }.orEmpty() }

    /** Permanently deletes the items with these ids, wherever they are. Returns how many were deleted. */
    fun deleteForever(ids: Collection<String>): Int = allStores().sumOf { it.deleteForever(ids) }

    /** Permanently deletes everything in every trash. Returns how many items were deleted. */
    fun empty(): Int = allStores().sumOf { it.empty() }

    /** Retention: deletes items trashed before [cutoffMillis], and leftovers of interrupted trashing, on every volume. */
    fun purgeOlderThan(cutoffMillis: Long): Int = allStores().sumOf { it.purgeOlderThan(cutoffMillis) }
}
