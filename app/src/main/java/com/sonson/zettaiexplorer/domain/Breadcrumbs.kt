package com.sonson.zettaiexplorer.domain

import java.io.File

/** One tappable step of the path bar. [name] is null for the storage root, which the UI labels itself. */
data class Crumb(val name: String?, val path: String)

/** Steps from [root] down to [dir]; just the root when [dir] is not inside it. */
fun breadcrumbs(root: File, dir: File): List<Crumb> {
    val steps = mutableListOf(Crumb(null, root.path))
    if (dir == root || !dir.path.startsWith(root.path + File.separator)) return steps
    var current = root
    dir.path.removePrefix(root.path + File.separator).split(File.separatorChar).filter { it.isNotEmpty() }.forEach { part ->
        current = File(current, part)
        steps += Crumb(part, current.path)
    }
    return steps
}
