package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.sonson.zettaiexplorer.domain.FileType

/**
 * The soft colour of each kind of file, used for its icon only (the text stays neutral, so the theme's single accent keeps its
 * meaning: selection and tags). Contrast of each tint against the ground is at least 4.2:1, above the 3:1 asked of graphics.
 */
data class TypeTints(
    val folder: Color,
    val image: Color,
    val video: Color,
    val document: Color,
    val apk: Color,
    val other: Color,
    val audio: Color,
) {
    fun of(type: FileType): Color = when (type) {
        FileType.Folder -> folder
        FileType.Image, FileType.Gif -> image
        FileType.Video -> video
        FileType.Audio -> audio
        FileType.Pdf, FileType.Html, FileType.Markdown, FileType.Text, FileType.Comic -> document
        FileType.Apk, FileType.Archive -> apk
        FileType.Other -> other
    }
}

/** The tints of the current theme and light or dark mode. */
val LocalTypeTints = staticCompositionLocalOf { SoberStyle.lightTints }

/** The line drawing that stands for this kind of file. */
fun FileType.glyph(): ImageVector = when (this) {
    FileType.Folder -> Glyphs.Folder
    FileType.Image, FileType.Gif -> Glyphs.Image
    FileType.Video -> Glyphs.Video
    FileType.Audio -> Glyphs.Audio
    FileType.Pdf -> Glyphs.Pdf
    FileType.Apk -> Glyphs.Apk
    FileType.Html -> Glyphs.Html
    FileType.Markdown, FileType.Text -> Glyphs.File
    FileType.Archive -> Glyphs.Archive
    FileType.Comic -> Glyphs.Pdf
    FileType.Other -> Glyphs.File
}
