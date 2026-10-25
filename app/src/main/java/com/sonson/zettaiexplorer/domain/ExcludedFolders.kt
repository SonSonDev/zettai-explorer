package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * The excluded folders that apply to a scan starting at [scopes]: only those strictly below a starting folder. A scan started
 * from inside an excluded folder, or from the folder itself, is not cut short, so the user can always search where they are.
 * Comparison is by whole path steps (`File.startsWith`), so "/a/bc" is not inside "/a/b".
 */
fun exclusionsFor(scopes: List<File>, excluded: Collection<String>): Set<String> =
    excluded.map(::File).filter { folder -> scopes.any { scope -> folder != scope && folder.startsWith(scope) } }.mapTo(HashSet()) { it.path }

/** Whether [file] lies inside (or is) one of the [exclusions] given by [exclusionsFor]. */
fun isExcluded(file: File, exclusions: Set<String>): Boolean = exclusions.isNotEmpty() && exclusions.any { file == File(it) || file.startsWith(File(it)) }
