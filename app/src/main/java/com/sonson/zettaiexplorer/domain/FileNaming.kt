package com.sonson.zettaiexplorer.domain

/**
 * [name] if free, otherwise "base (1).ext", "base (2).ext"… The extension is what follows the last dot, unless the dot
 * starts the name (".bashrc" has no extension).
 */
fun uniqueName(name: String, exists: (String) -> Boolean): String {
    if (!exists(name)) return name
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val extension = if (dot > 0) name.substring(dot) else ""
    var counter = 1
    while (true) {
        val candidate = "$base ($counter)$extension"
        if (!exists(candidate)) return candidate
        counter++
    }
}
