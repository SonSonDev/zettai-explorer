package com.sonson.zettaiexplorer.domain

/**
 * The room the [selected] paths take among [entries], or null when nothing is selected or a folder is: a folder's size needs a walk of its
 * tree, which a question must not wait for.
 */
fun selectedBytes(entries: List<FileEntry>, selected: Set<String>): Long? {
    val chosen = entries.filter { it.path in selected }
    return if (chosen.isEmpty() || chosen.any { it.type == FileType.Folder }) null else chosen.sumOf { it.sizeBytes }
}
