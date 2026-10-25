package com.sonson.zettaiexplorer.domain

import java.io.File

/** One file of a [DuplicateGroup]. */
data class DuplicateFile(val path: String, val modifiedMillis: Long)

/** Two or more files with exactly the same content (same bytes), each [sizeBytes] long. */
data class DuplicateGroup(val sizeBytes: Long, val files: List<DuplicateFile>) {
    /** The copy to keep when the others go: the oldest, then the one with the shortest path, then by path so the choice never changes. */
    val oldest: DuplicateFile
        get() = files.minWith(compareBy<DuplicateFile>({ it.modifiedMillis }, { it.path.length }, { it.path }))

    /** Every copy but [oldest]. */
    val allButOldest: List<String> get() = files.filter { it != oldest }.map { it.path }

    /** The space freed by deleting [count] copies of this group. */
    fun sizeOf(count: Int): Long = sizeBytes * count
}

/** The paths to select to keep the oldest copy of every group. */
fun keepOldestSelection(groups: List<DuplicateGroup>): Set<String> = groups.flatMapTo(LinkedHashSet()) { it.allButOldest }

/**
 * [selected] after the user taps [path]: toggled, except that the last copy of a group never gets selected (deleting every copy would lose
 * the file, which is the opposite of cleaning up).
 */
fun toggledDuplicate(groups: List<DuplicateGroup>, selected: Set<String>, path: String): Set<String> {
    if (path in selected) return selected - path
    val group = groups.firstOrNull { g -> g.files.any { it.path == path } } ?: return selected
    val others = group.files.count { it.path != path && it.path !in selected }
    return if (others == 0) selected else selected + path
}

/** The folder a duplicate lies in, shown under its name. */
fun DuplicateFile.folder(): String = File(path).parent.orEmpty()
