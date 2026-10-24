package com.sonson.zettaiexplorer.domain

import java.io.File

/** A saved search (words and `#tags`, maybe a type, maybe a folder) with the folder its matches are moved to. */
data class SortRule(
    val id: Long = 0,
    val name: String,
    val query: String,
    val type: TypeFilter?,
    /** The folder searched, null for every volume (a type view). */
    val scope: String?,
    val destination: String,
)

/**
 * What a rule run may actually move: matches already inside the [destination] stay where they are (nothing is flattened),
 * and a match nested inside another match goes with its parent instead of being moved twice. Order is kept.
 */
fun movable(matches: List<FileEntry>, destination: File): List<FileEntry> {
    val files = matches.map { File(it.path) }
    return matches.filterIndexed { index, _ ->
        val file = files[index]
        !file.startsWith(destination) && files.none { other -> other != file && file.startsWith(other) }
    }
}

/** The folder names of a typed destination ("Documents/Invoices" or with backslashes), ends trimmed. */
fun destinationSteps(typed: String): List<String> = typed.trim().trim('/', '\\').split('/', '\\')

/** Why a typed destination cannot be used, or null: relative to the volume, not empty, no "..", no "." step. */
fun checkDestination(typed: String): NameProblem? {
    val steps = destinationSteps(typed)
    if (steps.all { it.isEmpty() }) return NameProblem.Empty
    return if (steps.any { it == ".." || it == "." || it.isEmpty() }) NameProblem.ReservedDots else null
}
