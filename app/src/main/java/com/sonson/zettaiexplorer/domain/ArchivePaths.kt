package com.sonson.zettaiexplorer.domain

import java.io.File
import java.io.IOException

/**
 * One entry of an archive. [path] uses "/" and has neither a leading nor a trailing one. An [unsafe] entry is one whose name must not be used
 * (see [normalizedEntryPath]): [path] then holds the name as the archive wrote it, only to name the failure; it is never listed or written.
 */
data class ArchiveEntry(
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    val unsafe: Boolean = false,
)

/** One line of the folder being browsed inside an archive. [path] is the full path inside the archive. */
data class ArchiveRow(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedMillis: Long,
)

/**
 * The path an archive gives to an entry, cleaned: "\" read as "/", leading and trailing "/" and "." steps dropped. Null for a path that
 * must never be used (empty, or one that climbs out with a ".." step, or one holding a NUL): the entry is then refused, not repaired.
 */
fun normalizedEntryPath(raw: String): String? {
    if ('\u0000' in raw) return null
    val steps = raw.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." }
    if (steps.isEmpty() || steps.any { it == ".." }) return null
    return steps.joinToString("/")
}

/**
 * Where an entry lands under [root], or null when it would land outside it (a ".." step, an absolute path, a link trick): the "zip slip"
 * attack. The check is on the resolved paths, so it holds whatever the path looks like.
 */
fun safeDestination(root: File, entryPath: String): File? {
    val normalized = normalizedEntryPath(entryPath) ?: return null
    return try {
        val base = root.canonicalFile
        val target = File(base, normalized).canonicalFile
        if (target.path.startsWith(base.path.trimEnd(File.separatorChar) + File.separator)) target else null
    } catch (_: IOException) {
        null
    }
}

/**
 * The lines of folder [dir] ("" for the root of the archive): the entries directly in it, plus the folders only implied by the path of a deeper
 * entry (many archives hold no entry for a folder). Folders first, then by name ignoring case.
 */
fun archiveChildren(entries: List<ArchiveEntry>, dir: String): List<ArchiveRow> {
    val prefix = if (dir.isEmpty()) "" else "$dir/"
    val rows = linkedMapOf<String, ArchiveRow>()
    for (entry in entries) {
        if (entry.unsafe || !entry.path.startsWith(prefix) || entry.path == dir) continue
        val rest = entry.path.removePrefix(prefix)
        val name = rest.substringBefore('/')
        val nested = '/' in rest
        val existing = rows[name]
        rows[name] = when {
            nested -> ArchiveRow(prefix + name, name, true, 0, maxOf(existing?.modifiedMillis ?: 0, entry.modifiedMillis))
            entry.isDirectory -> ArchiveRow(prefix + name, name, true, 0, maxOf(existing?.modifiedMillis ?: 0, entry.modifiedMillis))
            else -> ArchiveRow(prefix + name, name, false, entry.sizeBytes, entry.modifiedMillis)
        }
    }
    return rows.values.sortedWith(compareByDescending<ArchiveRow> { it.isDirectory }.thenBy { it.name.lowercase() })
}

/** Whether [path] is one of [selected] or lies inside one of them. */
fun isSelectedOrInside(path: String, selected: Set<String>): Boolean =
    selected.any { path == it || path.startsWith("$it/") }

/**
 * Where the entry [path] goes when only [selected] items are extracted: each picked item lands at the top of the result under its own name, its
 * content below it. Null when the entry is not part of the selection.
 */
fun relativeToSelection(path: String, selected: Set<String>): String? {
    val owner = selected.filter { path == it || path.startsWith("$it/") }.maxByOrNull { it.length } ?: return null
    val parent = owner.substringBeforeLast('/', missingDelimiterValue = "")
    return if (parent.isEmpty()) path else path.removePrefix("$parent/")
}

/** The name of the folder an archive is extracted into: its file name without the last extension ("photos.zip" gives "photos"). */
fun extractionFolderName(archiveName: String): String {
    val dot = archiveName.lastIndexOf('.')
    val base = if (dot >= 0) archiveName.substring(0, dot) else archiveName
    return base.removeSuffix(".tar").ifBlank { "archive" }
}

/** The name of the zip made from [sources]: the item's own name if there is one, else the folder they are in. */
fun zipName(sources: List<File>, parent: File): String {
    val base = sources.singleOrNull()?.let { if (it.isDirectory) it.name else it.nameWithoutExtension.ifEmpty { it.name } }
        ?: parent.name.ifEmpty { "archive" }
    return "$base.zip"
}

/** The extensions of the archives the app opens (the file type "archive"); `archiveFormatOf` in the data layer picks the reader. */
val archiveExtensions = setOf("zip", "7z", "tar", "tgz", "tbz2", "txz", "gz", "bz2", "xz")
