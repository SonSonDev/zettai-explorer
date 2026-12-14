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

    val target: String
        get() = when (this) {
            Exports -> TargetExports
            Player -> TargetPlayer
            is OpenFile -> TargetFile
            is OpenFolder -> TargetFolder
        }

    /** The path the link carries, null for the list. */
    val argument: String?
        get() = when (this) {
            Exports, Player -> null
            is OpenFile -> path
            is OpenFolder -> path
        }

    companion object {
        const val ExtraTarget = "link_target"
        const val ExtraPath = "link_path"
        private const val TargetExports = "exports"
        private const val TargetPlayer = "player"
        private const val TargetFile = "file"
        private const val TargetFolder = "folder"

        /** The link written by [target] and [path], or null when they say nothing known (a normal launch has no extras). */
        fun from(target: String?, path: String?): AppLink? = when (target) {
            TargetExports -> Exports
            TargetPlayer -> Player
            TargetFile -> path?.takeIf { it.isNotBlank() }?.let(::OpenFile)
            TargetFolder -> path?.takeIf { it.isNotBlank() }?.let(::OpenFolder)
            else -> null
        }
    }
}
