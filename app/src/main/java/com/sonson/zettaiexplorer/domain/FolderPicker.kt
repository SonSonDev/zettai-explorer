package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * The steps of the folder picker's path bar: the root of the storage that holds [dir], then every folder down to [dir] itself. When no
 * storage in [roots] holds it, the steps start at the top of the path.
 */
fun pickerSteps(dir: File, roots: List<File>): List<File> {
    val root = roots.firstOrNull { dir == it || dir.startsWith(it) }
    val steps = mutableListOf<File>()
    var step: File? = dir
    while (step != null && (root == null || step != root)) {
        steps.add(step)
        step = step.parentFile
    }
    if (root != null) steps.add(root)
    return steps.reversed()
}
