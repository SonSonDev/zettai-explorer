package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints
import com.sonson.zettaiexplorer.ui.theme.glyph

/** The kind of file a type shortcut stands for, to borrow its icon and its tint. */
internal fun TypeFilter.fileType(): FileType = when (this) {
    TypeFilter.Images -> FileType.Image
    TypeFilter.Videos -> FileType.Video
    TypeFilter.Audio -> FileType.Audio
    TypeFilter.Pdf -> FileType.Pdf
    TypeFilter.Html -> FileType.Html
    TypeFilter.Apk -> FileType.Apk
}

internal fun TypeFilter.label(): Int = when (this) {
    TypeFilter.Images -> R.string.shortcut_images
    TypeFilter.Videos -> R.string.shortcut_videos
    TypeFilter.Audio -> R.string.shortcut_audio
    TypeFilter.Pdf -> R.string.shortcut_pdf
    TypeFilter.Html -> R.string.shortcut_html
    TypeFilter.Apk -> R.string.shortcut_apk
}

/** The name of a home entry, as the home page, the drawer, the tablet pane and the settings write it. */
internal fun HomeEntry.label(): Int = typeFilter?.label() ?: when (this) {
    HomeEntry.Gallery -> R.string.shortcut_gallery
    HomeEntry.Music -> R.string.shortcut_music
    HomeEntry.Comics -> R.string.shortcut_comics
    HomeEntry.Favourites -> R.string.shortcut_favourites
    HomeEntry.Recents -> R.string.shortcut_recents
    HomeEntry.Tags -> R.string.shortcut_tags
    HomeEntry.Downloads -> R.string.shortcut_downloads
    HomeEntry.Trash -> R.string.trash_title
    HomeEntry.Tools -> R.string.menu_tools
    else -> error("an entry with a type has its own label")
}

internal fun HomeEntry.glyph(): ImageVector = typeFilter?.fileType()?.glyph() ?: when (this) {
    HomeEntry.Gallery -> Glyphs.Gallery
    HomeEntry.Music -> Glyphs.Headphones
    HomeEntry.Comics -> Glyphs.Book
    HomeEntry.Favourites -> Glyphs.StarOutline
    HomeEntry.Recents -> Glyphs.Clock
    HomeEntry.Tags -> Glyphs.Tag
    HomeEntry.Downloads -> Glyphs.TrayDown
    HomeEntry.Trash -> Glyphs.Trash
    HomeEntry.Tools -> Glyphs.Stack
    else -> error("an entry with a type has its own icon")
}

/**
 * The colour of an entry, the same soft colours as the icons of the file lists: a type keeps its own, and the other entries borrow one so
 * the tiles of the home page tell each other apart (Gallery the pictures' green, Music the sounds' terracotta, Favourites the folders' ochre,
 * Downloads the theme's accent, Trash the error colour).
 */
@Composable
internal fun HomeEntry.tint(): Color {
    val tints = LocalTypeTints.current
    return typeFilter?.fileType()?.let { tints.of(it) } ?: when (this) {
        HomeEntry.Gallery -> tints.image
        HomeEntry.Music -> tints.audio
        HomeEntry.Comics -> tints.document
        HomeEntry.Favourites -> tints.folder
        HomeEntry.Recents -> tints.video
        HomeEntry.Tags -> tints.folder
        HomeEntry.Downloads -> MaterialTheme.colorScheme.primary
        HomeEntry.Trash -> MaterialTheme.colorScheme.error
        HomeEntry.Tools -> tints.document
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}
