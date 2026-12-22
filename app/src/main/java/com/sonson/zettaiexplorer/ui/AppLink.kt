package com.sonson.zettaiexplorer.ui

/**
 * Where a notification or the list of exports asks the app to go: the list itself, a file in the viewer, a folder in the explorer, or the player.
 * It travels as two strings in an intent's extras.
 */
sealed interface AppLink {
    data object Exports : AppLink

    /** The player page: what a tap on the media notification asks for. */
    data object Player : AppLink

    data class OpenFile(val path: String) : AppLink

    data class OpenFolder(val path: String) : AppLink

    /** The FTP page: where the quick settings tile sends the app when it cannot start the server by itself. */
    data object Ftp : AppLink

    /** The pages the launcher's shortcuts open (the three libraries, and the Recent page the FTP tile and old links use). */
    data object Recents : AppLink

    data object Comics : AppLink

    data object Music : AppLink

    data object Gallery : AppLink

    /** The page that manages the tags (rename, merge, delete), opened from the tag panel and the settings. */
    data object ManageTags : AppLink

    /** Files another app shared to the app (links to read, in the order sent). */
    data class Receive(val uris: List<String>) : AppLink

    /** A file another app asked us to open: shown by the viewer that fits its type. */
    data class View(val path: String) : AppLink

    val target: String
        get() = when (this) {
            Exports -> TargetExports
            Player -> TargetPlayer
            Ftp -> TargetFtp
            ManageTags -> TargetManageTags
            Recents -> TargetRecents
            Comics -> TargetComics
            Music -> TargetMusic
            Gallery -> TargetGallery
            is OpenFile -> TargetFile
            is OpenFolder -> TargetFolder
            is View -> TargetView
            is Receive -> TargetReceive
        }

    /** The path the link carries, null for the list. */
    val argument: String?
        get() = when (this) {
            Exports, Player, Ftp, ManageTags, Recents, Comics, Music, Gallery -> null
            is OpenFile -> path
            is OpenFolder -> path
            is View -> path
            // Links to read are never written into a notification.
            is Receive -> null
        }

    companion object {
        const val ExtraTarget = "link_target"
        const val ExtraPath = "link_path"
        private const val TargetExports = "exports"
        private const val TargetPlayer = "player"
        private const val TargetFtp = "ftp"
        private const val TargetManageTags = "tags"
        private const val TargetRecents = "recents"
        private const val TargetComics = "comics"
        private const val TargetMusic = "music"
        private const val TargetGallery = "gallery"
        private const val TargetFile = "file"
        private const val TargetFolder = "folder"
        private const val TargetView = "view"
        private const val TargetReceive = "receive"

        /** The link written by [target] and [path], or null when they say nothing known (a normal launch has no extras). */
        fun from(target: String?, path: String?): AppLink? = when (target) {
            TargetExports -> Exports
            TargetPlayer -> Player
            TargetFtp -> Ftp
            TargetManageTags -> ManageTags
            TargetRecents -> Recents
            TargetComics -> Comics
            TargetMusic -> Music
            TargetGallery -> Gallery
            TargetFile -> path?.takeIf { it.isNotBlank() }?.let(::OpenFile)
            TargetFolder -> path?.takeIf { it.isNotBlank() }?.let(::OpenFolder)
            TargetView -> path?.takeIf { it.isNotBlank() }?.let(::View)
            else -> null
        }
    }
}

/**
 * The screen that shows the file at [path] when another app asks to open it, by its type; null when no viewer of the app fits (audio plays
 * through the player and is not offered to the system, a file of another type is not either). [session] is new at each opening.
 */
fun screenForFile(path: String, session: Long): Screen? {
    val file = java.io.File(path)
    if (!file.isFile) return null
    return when (com.sonson.zettaiexplorer.domain.fileTypeOf(file.name, false)) {
        com.sonson.zettaiexplorer.domain.FileType.Image,
        com.sonson.zettaiexplorer.domain.FileType.Gif,
        com.sonson.zettaiexplorer.domain.FileType.Video -> Screen.Media(path, solo = true, session = session)
        com.sonson.zettaiexplorer.domain.FileType.Pdf -> Screen.PdfViewer(path)
        com.sonson.zettaiexplorer.domain.FileType.Comic -> Screen.Comic(path, session)
        com.sonson.zettaiexplorer.domain.FileType.Html, com.sonson.zettaiexplorer.domain.FileType.Markdown -> Screen.HtmlViewer(path)
        com.sonson.zettaiexplorer.domain.FileType.Text -> Screen.TextViewer(path)
        com.sonson.zettaiexplorer.domain.FileType.Archive -> Screen.Archive(path)
        else -> null
    }
}
