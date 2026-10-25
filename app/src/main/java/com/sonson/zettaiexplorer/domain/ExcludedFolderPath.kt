package com.sonson.zettaiexplorer.domain

import java.io.File

/** What typing a folder to exclude came to. */
sealed interface ExcludedFolderInput {
    /** The folder to store, as a full normalised path. */
    data class Ok(val folder: File) : ExcludedFolderInput

    /** Nothing typed. */
    data object Empty : ExcludedFolderInput

    /** A step of the path is "." or ".." (or empty): refused instead of guessed at. */
    data object Invalid : ExcludedFolderInput

    /** The path does not lie in a mounted storage. */
    data object Outside : ExcludedFolderInput

    /** A whole storage cannot be excluded: nothing could be searched any more. */
    data object WholeVolume : ExcludedFolderInput

    /** No such folder (a mistyped name, or a file). */
    data object NotAFolder : ExcludedFolderInput
}

/**
 * Turns what the user typed into the folder to exclude. A path starting with "/" is absolute (the way to name a folder of a card);
 * any other is relative to the first volume, the internal storage. It must be an existing folder ([isFolder]) inside one of
 * [volumes], and not a storage root, so a typing mistake is refused instead of silently excluding nothing.
 */
fun resolveExcludedFolder(typed: String, volumes: List<File>, isFolder: (File) -> Boolean = File::isDirectory): ExcludedFolderInput {
    val text = typed.trim().replace('\\', '/')
    if (text.isEmpty() || text.trim('/').isEmpty()) return ExcludedFolderInput.Empty
    val absolute = text.startsWith("/")
    val steps = text.trim('/').split('/')
    if (steps.any { it.isEmpty() || it == "." || it == ".." }) return ExcludedFolderInput.Invalid
    val primary = volumes.firstOrNull() ?: return ExcludedFolderInput.Outside
    val folder = if (absolute) File("/" + steps.joinToString("/")) else steps.fold(primary) { dir, step -> File(dir, step) }
    val volume = volumes.firstOrNull { folder == it || folder.startsWith(it) } ?: return ExcludedFolderInput.Outside
    if (folder == volume) return ExcludedFolderInput.WholeVolume
    return if (isFolder(folder)) ExcludedFolderInput.Ok(folder) else ExcludedFolderInput.NotAFolder
}
