package com.sonson.zettaiexplorer.ui.shortcut

import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.ui.AppLink
import java.io.File

/** What a pinned shortcut looks like on the home screen: the badge drawn on its icon. */
enum class PinKind { Page, Comic, Folder }

/** A shortcut to put on the launcher: where a tap goes ([link]), the badge of its icon and its name. */
data class PinTarget(val link: AppLink, val kind: PinKind, val label: String)

/**
 * The shortcut that can be pinned for the item at [path], or null when there is none: only a page (HTML, Markdown), a comic and a folder
 * are offered, and nothing of the vault, whose names must not show on the home screen (a shortcut would also skip the lock).
 */
fun pinTargetOf(path: String, type: FileType, inVault: Boolean): PinTarget? {
    if (inVault) return null
    val file = File(path)
    val name = file.name.ifBlank { path }
    return when (type) {
        FileType.Folder -> PinTarget(AppLink.OpenFolder(path), PinKind.Folder, name)
        FileType.Html, FileType.Markdown -> PinTarget(AppLink.View(path), PinKind.Page, file.nameWithoutExtension.ifBlank { name })
        FileType.Comic -> PinTarget(AppLink.View(path), PinKind.Comic, file.nameWithoutExtension.ifBlank { name })
        else -> null
    }
}

/** A launcher keeps one shortcut per id: pinning the same item again updates it instead of adding a second icon. */
val PinTarget.id: String get() = "pin:${link.target}:${link.argument.orEmpty()}"

/**
 * The folder to show when the item a shortcut (or a link) points at is gone: the nearest ancestor that still exists, or null when none does
 * (a card that was removed leaves nothing worth showing). The top of a volume's name list (`/storage`, `/`) is never offered.
 */
fun nearestExistingFolder(path: String): File? =
    generateSequence(File(path).parentFile) { it.parentFile }
        .takeWhile { it.toPath().nameCount >= 2 }
        .firstOrNull { it.isDirectory }
