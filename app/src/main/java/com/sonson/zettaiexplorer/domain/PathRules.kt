package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * Whether pasting [sources] into [destination] can do anything. A move into the folder the files already live in does
 * nothing; a folder cannot be pasted into itself or one of its own sub-folders. Uses `File` comparisons, which work on
 * whole path segments ("/a/bc" is not inside "/a/b") whatever the platform's separator.
 */
fun canPasteInto(
    destination: File,
    sources: List<File>,
    isMove: Boolean,
    isDirectory: (File) -> Boolean = File::isDirectory,
): Boolean {
    if (sources.isEmpty()) return false
    if (sources.any { isDirectory(it) && destination.startsWith(it) }) return false
    if (isMove && sources.all { it.parentFile == destination }) return false
    return true
}
