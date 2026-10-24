package com.sonson.zettaiexplorer.domain

import java.io.File

/** A mounted storage volume. [label] is null for the primary (internal) one, which the UI names itself. */
data class StorageRoot(val path: String, val label: String?, val primary: Boolean) {
    val dir: File get() = File(path)
}

/** The volume that holds [file]: the root with the longest path that contains it, or null if none does. */
fun volumeOf(roots: List<StorageRoot>, file: File): StorageRoot? =
    roots.filter { file.path == it.path || file.path.startsWith(it.path + File.separator) }.maxByOrNull { it.path.length }
