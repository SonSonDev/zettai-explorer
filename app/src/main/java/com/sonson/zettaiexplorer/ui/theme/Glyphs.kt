package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The app's icons: one family of thin-line drawings on a 24 unit grid (stroke 1.25, square ends), written here so they match the Ma
 * theme and need no icon library. Drawn in black; the `Icon` that shows one tints it. Decorative next to a label, described when alone.
 */
object Glyphs {
    private fun circle(builder: PathBuilder, cx: Float, cy: Float, r: Float) = with(builder) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    private fun glyph(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.25f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter,
                pathBuilder = block,
            )
            .build()

    val Folder: ImageVector by lazy {
        glyph("Folder") { moveTo(3.5f, 7.5f); horizontalLineTo(9.5f); lineTo(11.5f, 9.5f); horizontalLineTo(20.5f); verticalLineTo(19f); horizontalLineTo(3.5f); close() }
    }

    val FolderOff: ImageVector by lazy {
        glyph("FolderOff") {
            moveTo(3.5f, 7.5f); horizontalLineTo(9.5f); lineTo(11.5f, 9.5f); horizontalLineTo(20.5f); verticalLineTo(19f); horizontalLineTo(3.5f); close()
            moveTo(4f, 21f); lineTo(21f, 4f)
        }
    }

    val Clock: ImageVector by lazy {
        glyph("Clock") {
            moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
            moveTo(12f, 7.5f); verticalLineTo(12f); lineTo(15.5f, 14f)
        }
    }

    val Stack: ImageVector by lazy {
        glyph("Stack") { moveTo(4f, 9f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(4f); close(); moveTo(6f, 6f); horizontalLineTo(18f); moveTo(8f, 3f); horizontalLineTo(16f) }
    }

    val Mosaic: ImageVector by lazy {
        glyph("Mosaic") {
            moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
            moveTo(4f, 12f); horizontalLineTo(20f); moveTo(13f, 5f); verticalLineTo(12f); moveTo(9f, 12f); verticalLineTo(19f)
        }
    }

    val Masonry: ImageVector by lazy {
        glyph("Masonry") {
            moveTo(4f, 4f); horizontalLineTo(10.5f); verticalLineTo(14f); horizontalLineTo(4f); close()
            moveTo(13.5f, 4f); horizontalLineTo(20f); verticalLineTo(9f); horizontalLineTo(13.5f); close()
            moveTo(4f, 17f); horizontalLineTo(10.5f); verticalLineTo(20f); horizontalLineTo(4f); close()
            moveTo(13.5f, 12f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(13.5f); close()
        }
    }

    val SingleColumn: ImageVector by lazy {
        glyph("SingleColumn") {
            moveTo(6f, 4f); horizontalLineTo(18f); verticalLineTo(10.5f); horizontalLineTo(6f); close()
            moveTo(6f, 13.5f); horizontalLineTo(18f); verticalLineTo(20f); horizontalLineTo(6f); close()
        }
    }

    val Disc: ImageVector by lazy {
        glyph("Disc") {
            moveTo(12f, 3.5f); arcTo(8.5f, 8.5f, 0f, true, true, 11.99f, 3.5f)
            moveTo(12f, 10f); arcTo(2f, 2f, 0f, true, true, 11.99f, 10f)
        }
    }

    val Person: ImageVector by lazy {
        glyph("Person") {
            moveTo(12f, 4f); arcTo(4f, 4f, 0f, true, true, 11.99f, 4f)
            moveTo(4.5f, 20f); curveTo(5.5f, 16f, 8.5f, 14.5f, 12f, 14.5f); curveTo(15.5f, 14.5f, 18.5f, 16f, 19.5f, 20f)
        }
    }

    val Bookmark: ImageVector by lazy {
        glyph("Bookmark") { moveTo(7f, 4f); horizontalLineTo(17f); verticalLineTo(20f); lineTo(12f, 16f); lineTo(7f, 20f); close() }
    }

    val Unread: ImageVector by lazy {
        glyph("Unread") { moveTo(12f, 6f); arcTo(6f, 6f, 0f, true, true, 11.99f, 6f) }
    }

    val Menu: ImageVector by lazy {
        glyph("Menu") { moveTo(4f, 7f); horizontalLineTo(20f); moveTo(4f, 12f); horizontalLineTo(20f); moveTo(4f, 17f); horizontalLineTo(20f) }
    }

    val Book: ImageVector by lazy {
        glyph("Book") {
            moveTo(12f, 7f); lineTo(8f, 5f); horizontalLineTo(3.5f); verticalLineTo(17.5f); horizontalLineTo(8f); lineTo(12f, 19.5f)
            lineTo(16f, 17.5f); horizontalLineTo(20.5f); verticalLineTo(5f); horizontalLineTo(16f); close()
            moveTo(12f, 7f); verticalLineTo(19.5f)
        }
    }

    val Image: ImageVector by lazy {
        glyph("Image") {
            moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
            circle(this, 9f, 9.5f, 1.6f)
            moveTo(4f, 16f); lineTo(9f, 12f); lineTo(13f, 15.5f); lineTo(16f, 13f); lineTo(20f, 16.5f)
        }
    }

    val Gallery: ImageVector by lazy {
        glyph("Gallery") {
            moveTo(4f, 4f); horizontalLineTo(10.5f); verticalLineTo(10.5f); horizontalLineTo(4f); close()
            moveTo(13.5f, 4f); horizontalLineTo(20f); verticalLineTo(10.5f); horizontalLineTo(13.5f); close()
            moveTo(4f, 13.5f); horizontalLineTo(10.5f); verticalLineTo(20f); horizontalLineTo(4f); close()
            moveTo(13.5f, 13.5f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(13.5f); close()
        }
    }

    val Layout: ImageVector by lazy {
        glyph("Layout") {
            moveTo(4f, 5f); horizontalLineTo(11f); verticalLineTo(11f); horizontalLineTo(4f); close()
            moveTo(13f, 5f); horizontalLineTo(20f); verticalLineTo(11f); horizontalLineTo(13f); close()
            moveTo(4f, 13f); horizontalLineTo(9f); verticalLineTo(19f); horizontalLineTo(4f); close()
            moveTo(11f, 13f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(11f); close()
        }
    }

    /** Small pages in rows: the page of thumbnails. */
    val Thumbnails: ImageVector by lazy {
        glyph("Thumbnails") {
            for (x in listOf(4f, 9.5f, 15f)) for (y in listOf(4f, 9.5f, 15f)) {
                moveTo(x, y); horizontalLineTo(x + 5f); verticalLineTo(y + 5f); horizontalLineTo(x); close()
            }
        }
    }

    val Crop: ImageVector by lazy {
        glyph("Crop") {
            moveTo(7f, 3f); verticalLineTo(17f); horizontalLineTo(21f)
            moveTo(3f, 7f); horizontalLineTo(17f); verticalLineTo(21f)
        }
    }

    val RotateRight: ImageVector by lazy {
        glyph("RotateRight") {
            moveTo(5f, 14f); arcTo(7f, 7f, 0f, true, true, 17.5f, 9f)
            moveTo(18f, 3.5f); verticalLineTo(9.5f); horizontalLineTo(12f)
        }
    }

    val RotateLeft: ImageVector by lazy {
        glyph("RotateLeft") {
            moveTo(19f, 14f); arcTo(7f, 7f, 0f, true, false, 6.5f, 9f)
            moveTo(6f, 3.5f); verticalLineTo(9.5f); horizontalLineTo(12f)
        }
    }

    val FlipHorizontal: ImageVector by lazy {
        glyph("FlipHorizontal") {
            moveTo(12f, 3f); verticalLineTo(21f)
            moveTo(9f, 7f); lineTo(4f, 17f); horizontalLineTo(9f); close()
            moveTo(15f, 7f); lineTo(20f, 17f); horizontalLineTo(15f); close()
        }
    }

    val FlipVertical: ImageVector by lazy {
        glyph("FlipVertical") {
            moveTo(3f, 12f); horizontalLineTo(21f)
            moveTo(7f, 9f); lineTo(17f, 4f); verticalLineTo(9f); close()
            moveTo(7f, 15f); lineTo(17f, 20f); verticalLineTo(15f); close()
        }
    }

    val Sort: ImageVector by lazy {
        glyph("Sort") {
            moveTo(8f, 19f); verticalLineTo(5f); moveTo(4.5f, 8.5f); lineTo(8f, 5f); lineTo(11.5f, 8.5f)
            moveTo(16f, 5f); verticalLineTo(19f); moveTo(12.5f, 15.5f); lineTo(16f, 19f); lineTo(19.5f, 15.5f)
        }
    }

    val Grip: ImageVector by lazy {
        glyph("Grip") {
            for (x in listOf(9f, 15f)) for (y in listOf(7f, 12f, 17f)) { moveTo(x, y - 0.5f); verticalLineTo(y + 0.5f) }
        }
    }

    /** Headphones: the music library, to tell it from [Audio] (a note), which stands for a sound file. */
    val Headphones: ImageVector by lazy {
        glyph("Headphones") {
            moveTo(4.5f, 14f); arcTo(7.5f, 7.5f, 0f, false, true, 19.5f, 14f)
            moveTo(4.5f, 14f); horizontalLineTo(8f); verticalLineTo(19.5f); horizontalLineTo(4.5f); close()
            moveTo(16f, 14f); horizontalLineTo(19.5f); verticalLineTo(19.5f); horizontalLineTo(16f); close()
        }
    }

    val Home: ImageVector by lazy {
        glyph("Home") {
            moveTo(3.5f, 11f); lineTo(12f, 4f); lineTo(20.5f, 11f)
            moveTo(5.5f, 9.5f); verticalLineTo(20f); horizontalLineTo(18.5f); verticalLineTo(9.5f)
            moveTo(10f, 20f); verticalLineTo(14f); horizontalLineTo(14f); verticalLineTo(20f)
        }
    }

    val Undo: ImageVector by lazy {
        glyph("Undo") {
            moveTo(9f, 6f); lineTo(4f, 11f); lineTo(9f, 16f)
            moveTo(4f, 11f); horizontalLineTo(14f); arcTo(5f, 5f, 0f, false, true, 14f, 21f); horizontalLineTo(9f)
        }
    }

    val Redo: ImageVector by lazy {
        glyph("Redo") {
            moveTo(15f, 6f); lineTo(20f, 11f); lineTo(15f, 16f)
            moveTo(20f, 11f); horizontalLineTo(10f); arcTo(5f, 5f, 0f, false, false, 10f, 21f); horizontalLineTo(15f)
        }
    }

    val Compare: ImageVector by lazy {
        glyph("Compare") {
            moveTo(4f, 5f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
            moveTo(12f, 5f); verticalLineTo(19f)
        }
    }

    val Resize: ImageVector by lazy {
        glyph("Resize") {
            moveTo(14f, 5f); horizontalLineTo(19f); verticalLineTo(10f)
            moveTo(19f, 5f); lineTo(13f, 11f)
            moveTo(10f, 19f); horizontalLineTo(5f); verticalLineTo(14f)
            moveTo(5f, 19f); lineTo(11f, 13f)
        }
    }

    val Light: ImageVector by lazy {
        glyph("Light") {
            circle(this, 12f, 12f, 3.5f)
            moveTo(12f, 3.5f); verticalLineTo(6f)
            moveTo(12f, 18f); verticalLineTo(20.5f)
            moveTo(3.5f, 12f); horizontalLineTo(6f)
            moveTo(18f, 12f); horizontalLineTo(20.5f)
            moveTo(6f, 6f); lineTo(7.8f, 7.8f)
            moveTo(16.2f, 16.2f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(16.2f, 7.8f)
            moveTo(7.8f, 16.2f); lineTo(6f, 18f)
        }
    }

    /** A prompt chevron over a cursor line: the terminal. */
    /** Two arrows, one each way: a transfer. */
    val Transfer: ImageVector by lazy {
        glyph("Transfer") {
            moveTo(8f, 19f); verticalLineTo(5f); moveTo(4f, 9f); lineTo(8f, 5f); lineTo(12f, 9f)
            moveTo(16f, 5f); verticalLineTo(19f); moveTo(12f, 15f); lineTo(16f, 19f); lineTo(20f, 15f)
        }
    }

    val Terminal: ImageVector by lazy {
        glyph("Terminal") {
            moveTo(4f, 7f); lineTo(10f, 12f); lineTo(4f, 17f)
            moveTo(12f, 18f); lineTo(20f, 18f)
        }
    }

    val Refresh: ImageVector by lazy {
        glyph("Refresh") {
            moveTo(19f, 12f)
            arcTo(7f, 7f, 0f, true, true, 12f, 5f)
            moveTo(9.5f, 2.5f); lineTo(12f, 5f); lineTo(9.5f, 7.5f)
        }
    }

    /** A picture frame with its corners marked: the one picture taken out of a video. */
    val Frame: ImageVector by lazy {
        glyph("Frame") {
            moveTo(4f, 8f); verticalLineTo(4f); horizontalLineTo(8f)
            moveTo(16f, 4f); horizontalLineTo(20f); verticalLineTo(8f)
            moveTo(20f, 16f); verticalLineTo(20f); horizontalLineTo(16f)
            moveTo(8f, 20f); horizontalLineTo(4f); verticalLineTo(16f)
            circle(this, 12f, 12f, 3f)
        }
    }

    /** Two beamed notes: a sound. */
    val Audio: ImageVector by lazy {
        glyph("Audio") {
            moveTo(9f, 18f); verticalLineTo(5f); lineTo(19f, 3f); verticalLineTo(16f)
            moveTo(9f, 9f); lineTo(19f, 7f)
            circle(this, 6.5f, 18f, 2.5f)
            circle(this, 16.5f, 16f, 2.5f)
        }
    }

    /** Angle brackets around a slash: a web page. */
    val Html: ImageVector by lazy {
        glyph("Html") {
            moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f)
            moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f)
            moveTo(13.5f, 5f); lineTo(10.5f, 19f)
        }
    }

    /** A globe: the page may use the network. */
    val Network: ImageVector by lazy {
        glyph("Network") {
            circle(this, 12f, 12f, 8.5f)
            moveTo(3.5f, 12f); horizontalLineTo(20.5f)
            moveTo(12f, 3.5f); arcTo(4f, 8.5f, 0f, false, true, 12f, 20.5f); arcTo(4f, 8.5f, 0f, false, true, 12f, 3.5f)
        }
    }

    val Info: ImageVector by lazy {
        glyph("Info") {
            circle(this, 12f, 12f, 8.5f)
            moveTo(12f, 11f); verticalLineTo(16.5f)
            moveTo(12f, 7.5f); verticalLineTo(8.5f)
        }
    }

    val Hide: ImageVector by lazy {
        glyph("Hide") {
            moveTo(4f, 4f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(4f); close()
            moveTo(9.5f, 4f); verticalLineTo(20f)
            moveTo(15f, 4f); verticalLineTo(20f)
            moveTo(4f, 9.5f); horizontalLineTo(20f)
            moveTo(4f, 15f); horizontalLineTo(20f)
        }
    }

    val Filters: ImageVector by lazy {
        glyph("Filters") {
            circle(this, 9.5f, 10f, 5.5f)
            circle(this, 14.5f, 14f, 5.5f)
        }
    }

    val Video: ImageVector by lazy {
        glyph("Video") {
            moveTo(3.5f, 6f); horizontalLineTo(20.5f); verticalLineTo(18f); horizontalLineTo(3.5f); close()
            moveTo(10f, 9f); lineTo(15f, 12f); lineTo(10f, 15f); close()
        }
    }

    val Pdf: ImageVector by lazy {
        glyph("Pdf") {
            moveTo(6f, 3.5f); horizontalLineTo(14f); lineTo(18.5f, 8f); verticalLineTo(20.5f); horizontalLineTo(6f); close()
            moveTo(14f, 3.5f); verticalLineTo(8f); horizontalLineTo(18.5f)
            moveTo(9f, 12f); horizontalLineTo(15.5f); moveTo(9f, 15f); horizontalLineTo(15.5f); moveTo(9f, 18f); horizontalLineTo(12.5f)
        }
    }

    val File: ImageVector by lazy {
        glyph("File") {
            moveTo(6f, 3.5f); horizontalLineTo(14f); lineTo(18.5f, 8f); verticalLineTo(20.5f); horizontalLineTo(6f); close()
            moveTo(14f, 3.5f); verticalLineTo(8f); horizontalLineTo(18.5f)
        }
    }

    val Apk: ImageVector by lazy {
        glyph("Apk") {
            moveTo(12f, 3.5f); lineTo(19.5f, 7.5f); verticalLineTo(16.5f); lineTo(12f, 20.5f); lineTo(4.5f, 16.5f); verticalLineTo(7.5f); close()
            moveTo(4.5f, 7.5f); lineTo(12f, 11.5f); lineTo(19.5f, 7.5f); moveTo(12f, 11.5f); verticalLineTo(20.5f)
        }
    }

    /** A closed box with a zip line down its front: an archive. */
    val Archive: ImageVector by lazy {
        glyph("Archive") {
            moveTo(5.5f, 3.5f); horizontalLineTo(18.5f); verticalLineTo(20.5f); horizontalLineTo(5.5f); close()
            moveTo(12f, 3.5f); verticalLineTo(8f)
            moveTo(10f, 8f); horizontalLineTo(14f); verticalLineTo(13f); horizontalLineTo(10f); close()
        }
    }

    val StarOutline: ImageVector by lazy {
        glyph("StarOutline") {
            moveTo(12f, 3.8f); lineTo(14.5f, 9.1f); lineTo(20.3f, 9.8f); lineTo(16f, 13.8f); lineTo(17.1f, 19.5f)
            lineTo(12f, 16.6f); lineTo(6.9f, 19.5f); lineTo(8f, 13.8f); lineTo(3.7f, 9.8f); lineTo(9.5f, 9.1f); close()
        }
    }

    val Tag: ImageVector by lazy {
        glyph("Tag") {
            moveTo(4f, 12.5f); lineTo(12.5f, 4f); horizontalLineTo(20f); verticalLineTo(11.5f); lineTo(11.5f, 20f); close()
            circle(this, 16f, 8f, 1.3f)
        }
    }

    val Cut: ImageVector by lazy {
        glyph("Cut") {
            circle(this, 7f, 17.5f, 2.5f); circle(this, 17f, 17.5f, 2.5f)
            moveTo(8.7f, 15.7f); lineTo(18f, 4f); moveTo(15.3f, 15.7f); lineTo(6f, 4f)
        }
    }

    val Copy: ImageVector by lazy {
        glyph("Copy") {
            moveTo(9f, 8.5f); horizontalLineTo(20.5f); verticalLineTo(20.5f); horizontalLineTo(9f); close()
            moveTo(5.5f, 15.5f); verticalLineTo(3.5f); horizontalLineTo(15f)
        }
    }

    val Pencil: ImageVector by lazy {
        glyph("Pencil") {
            moveTo(4f, 20f); lineTo(5f, 15.5f); lineTo(16.5f, 4f); lineTo(20f, 7.5f); lineTo(8.5f, 19f); close()
            moveTo(14.5f, 6f); lineTo(18f, 9.5f)
        }
    }

    val Share: ImageVector by lazy {
        glyph("Share") {
            circle(this, 6f, 12f, 2.2f); circle(this, 17f, 6f, 2.2f); circle(this, 17f, 18f, 2.2f)
            moveTo(8f, 11f); lineTo(15f, 7f); moveTo(8f, 13f); lineTo(15f, 17f)
        }
    }

    val Trash: ImageVector by lazy {
        glyph("Trash") {
            moveTo(5f, 7f); horizontalLineTo(19f)
            moveTo(9.5f, 7f); verticalLineTo(4.5f); horizontalLineTo(14.5f); verticalLineTo(7f)
            moveTo(6.5f, 7f); lineTo(7.5f, 20.5f); horizontalLineTo(16.5f); lineTo(17.5f, 7f)
            moveTo(10.5f, 11f); verticalLineTo(17f); moveTo(13.5f, 11f); verticalLineTo(17f)
        }
    }

    /** An arrow into a tray: Downloads, and importing data. */
    val TrayDown: ImageVector by lazy {
        glyph("TrayDown") {
            moveTo(12f, 4f); verticalLineTo(15f); moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
            moveTo(4.5f, 19.5f); horizontalLineTo(19.5f)
        }
    }

    /** An arrow out of a tray: exporting data. */
    val TrayUp: ImageVector by lazy {
        glyph("TrayUp") {
            moveTo(12f, 15f); verticalLineTo(4f); moveTo(7.5f, 8.5f); lineTo(12f, 4f); lineTo(16.5f, 8.5f)
            moveTo(4.5f, 19.5f); horizontalLineTo(19.5f)
        }
    }

    /** An arrow turning back: restoring from the trash. */
    val Restore: ImageVector by lazy {
        glyph("Restore") {
            moveTo(8.5f, 5.5f); lineTo(5f, 9f); lineTo(8.5f, 12.5f)
            moveTo(5f, 9f); horizontalLineTo(14f)
            arcTo(5f, 5f, 0f, false, true, 14f, 19f)
            horizontalLineTo(8f)
        }
    }

    val Drive: ImageVector by lazy {
        glyph("Drive") {
            moveTo(4f, 13f); horizontalLineTo(20f); verticalLineTo(19f); horizontalLineTo(4f); close()
            moveTo(4f, 13f); lineTo(6.5f, 5.5f); horizontalLineTo(17.5f); lineTo(20f, 13f)
            moveTo(15.5f, 16f); horizontalLineTo(17f)
        }
    }

    val Sliders: ImageVector by lazy {
        glyph("Sliders") {
            moveTo(4f, 8f); horizontalLineTo(7f); moveTo(11f, 8f); horizontalLineTo(20f)
            moveTo(4f, 16f); horizontalLineTo(13f); moveTo(17f, 16f); horizontalLineTo(20f)
            circle(this, 9f, 8f, 2f); circle(this, 15f, 16f, 2f)
        }
    }

    val Padlock: ImageVector by lazy {
        glyph("Padlock") {
            moveTo(6f, 11f); horizontalLineTo(18f); verticalLineTo(20f); horizontalLineTo(6f); close()
            moveTo(8.5f, 11f); verticalLineTo(8f); curveTo(8.5f, 4.5f, 15.5f, 4.5f, 15.5f, 8f); verticalLineTo(11f)
            moveTo(12f, 14.5f); verticalLineTo(16.5f)
        }
    }

    val Funnel: ImageVector by lazy {
        glyph("Funnel") {
            moveTo(4f, 5f); horizontalLineTo(20f); lineTo(14f, 12.5f); verticalLineTo(19f); lineTo(10f, 17f); verticalLineTo(12.5f); close()
        }
    }

    val Search: ImageVector by lazy {
        glyph("Search") {
            circle(this, 10.5f, 10.5f, 6f)
            moveTo(15f, 15f); lineTo(20.5f, 20.5f)
        }
    }

    private fun solid(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .path(fill = SolidColor(Color.Black), pathBuilder = block)
            .build()

    /** The player's controls are solid shapes, which read better over a picture than thin lines. */
    val Play: ImageVector by lazy { solid("Play") { moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close() } }

    val Pause: ImageVector by lazy {
        solid("Pause") {
            moveTo(7f, 5f); horizontalLineTo(10.5f); verticalLineTo(19f); horizontalLineTo(7f); close()
            moveTo(13.5f, 5f); horizontalLineTo(17f); verticalLineTo(19f); horizontalLineTo(13.5f); close()
        }
    }

    val SkipPrevious: ImageVector by lazy {
        solid("SkipPrevious") {
            moveTo(6f, 5f); horizontalLineTo(8.5f); verticalLineTo(19f); horizontalLineTo(6f); close()
            moveTo(18f, 5f); lineTo(18f, 19f); lineTo(9.5f, 12f); close()
        }
    }

    val SkipNext: ImageVector by lazy {
        solid("SkipNext") {
            moveTo(15.5f, 5f); horizontalLineTo(18f); verticalLineTo(19f); horizontalLineTo(15.5f); close()
            moveTo(6f, 5f); lineTo(14.5f, 12f); lineTo(6f, 19f); close()
        }
    }

    /** Two arrows chasing each other round a loop: repeat. */
    val Repeat: ImageVector by lazy {
        glyph("Repeat") {
            moveTo(5f, 11f); verticalLineTo(9f); horizontalLineTo(19f)
            moveTo(16f, 6f); lineTo(19f, 9f); lineTo(16f, 12f)
            moveTo(19f, 13f); verticalLineTo(15f); horizontalLineTo(5f)
            moveTo(8f, 12f); lineTo(5f, 15f); lineTo(8f, 18f)
        }
    }

    /** The repeat loop with a "1": the current track again. */
    val RepeatOne: ImageVector by lazy {
        glyph("RepeatOne") {
            moveTo(5f, 11f); verticalLineTo(9f); horizontalLineTo(19f)
            moveTo(16f, 6f); lineTo(19f, 9f); lineTo(16f, 12f)
            moveTo(19f, 13f); verticalLineTo(15f); horizontalLineTo(5f)
            moveTo(8f, 12f); lineTo(5f, 15f); lineTo(8f, 18f)
            moveTo(11f, 11.5f); lineTo(12.5f, 10.5f); verticalLineTo(13.5f)
        }
    }

    /** Two lines crossing: shuffle. */
    val Shuffle: ImageVector by lazy {
        glyph("Shuffle") {
            moveTo(4f, 7f); horizontalLineTo(8f); lineTo(16f, 17f); horizontalLineTo(20f)
            moveTo(4f, 17f); horizontalLineTo(8f); lineTo(16f, 7f); horizontalLineTo(20f)
            moveTo(17.5f, 4.5f); lineTo(20f, 7f); lineTo(17.5f, 9.5f)
            moveTo(17.5f, 14.5f); lineTo(20f, 17f); lineTo(17.5f, 19.5f)
        }
    }

    val Contrast: ImageVector by lazy {
        glyph("Contrast") {
            circle(this, 12f, 12f, 8f)
            moveTo(12f, 4f); verticalLineTo(20f)
        }
    }
}
