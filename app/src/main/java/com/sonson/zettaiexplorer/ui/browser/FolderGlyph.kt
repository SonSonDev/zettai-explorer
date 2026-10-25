package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** A folder drawn with a thin line (the Ma style's folder mark); tinted by the `Icon` that shows it. */
internal val FolderGlyph: ImageVector = ImageVector.Builder(
    name = "FolderGlyph",
    defaultWidth = 22.dp,
    defaultHeight = 22.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.25f) {
    moveTo(3.5f, 7.5f)
    horizontalLineTo(9.5f)
    lineTo(11.5f, 9.5f)
    horizontalLineTo(20.5f)
    verticalLineTo(19f)
    horizontalLineTo(3.5f)
    close()
}.build()
