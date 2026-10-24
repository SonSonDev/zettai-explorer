package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * One visible line of the tablet's folder tree. [name] is null for the storage root, which the UI labels itself.
 * [loaded] is false until the folder's sub-folders have been listed, so the UI can show a chevron before knowing.
 */
data class TreeRow(val path: String, val name: String?, val depth: Int, val expanded: Boolean, val loaded: Boolean)

/**
 * The lines to draw: every volume of [roots] as a top-level line, then, under every expanded folder, its sub-folders
 * from [children] (already sorted). A volume line carries the volume's label (null for the internal storage).
 */
fun treeRows(roots: List<StorageRoot>, children: Map<String, List<File>>, expanded: Set<String>): List<TreeRow> {
    val rows = mutableListOf<TreeRow>()
    fun add(dir: File, name: String?, depth: Int) {
        val open = dir.path in expanded
        rows += TreeRow(dir.path, name, depth, open, loaded = dir.path in children)
        if (open) children[dir.path].orEmpty().forEach { add(it, it.name, depth + 1) }
    }
    roots.forEach { add(it.dir, it.label, 0) }
    return rows
}

/** Folders to open so that [dir] is visible and its own sub-folders show: every step from [root] down to [dir]. */
fun pathToExpand(root: File, dir: File): Set<String> = breadcrumbs(root, dir).mapTo(LinkedHashSet()) { it.path }
