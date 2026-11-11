package com.sonson.zettaiexplorer.domain

import java.io.File

/** What typing a path to go to came to. */
sealed interface GoToInput {
    /** The folder to open, as a full normalised path. */
    data class Ok(val folder: File) : GoToInput

    /** Nothing typed. */
    data object Empty : GoToInput

    /** A step of the path is "." or ".." (or empty): refused instead of guessed at. */
    data object Invalid : GoToInput

    /** The path does not lie in a mounted storage. */
    data object Outside : GoToInput

    /** No such folder (a mistyped name, or a file). */
    data object NotAFolder : GoToInput
}

private const val SdcardAlias = "/sdcard"

/**
 * Turns what the user typed into the folder to open. A path starting with "/" is absolute (the way to name a folder of a card; "/sdcard"
 * stands for the internal storage, the name every shell and many apps use for it); any other is relative to [base], the root of the
 * volume being browsed. It must be an existing folder ([isFolder]) inside one of [volumes]. Unlike an exclusion, a storage root is a
 * fine place to go to.
 */
fun resolveGoToPath(typed: String, volumes: List<File>, base: File, isFolder: (File) -> Boolean = File::isDirectory): GoToInput {
    var text = typed.trim().replace('\\', '/')
    if (text.trim('/').isEmpty()) return GoToInput.Empty
    val primary = volumes.firstOrNull() ?: return GoToInput.Outside
    if (text == SdcardAlias || text.startsWith("$SdcardAlias/")) text = primary.path.replace('\\', '/') + text.removePrefix(SdcardAlias)
    val steps = text.trim('/').split('/')
    if (steps.any { it.isEmpty() || it == "." || it == ".." }) return GoToInput.Invalid
    val folder = if (text.startsWith("/")) File("/" + steps.joinToString("/")) else steps.fold(base) { dir, step -> File(dir, step) }
    if (volumes.none { folder == it || folder.startsWith(it) }) return GoToInput.Outside
    return if (isFolder(folder)) GoToInput.Ok(folder) else GoToInput.NotAFolder
}
