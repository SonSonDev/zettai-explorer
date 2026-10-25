package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The look every list row shares (explorer and trash), taken from the current [UiStyle]: at least the style's row height (it grows
 * with a large font, never clips), the tinted background of a selected row, a hairline under the row and a thin accent bar on the
 * left of a selected one when the style asks for them.
 */
@Composable
fun Modifier.styledRow(selected: Boolean): Modifier {
    val style = LocalUiStyle.current
    val hairline = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val tint = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    return this
        .fillMaxWidth()
        .heightIn(min = style.rowHeight)
        .background(tint)
        .drawBehind {
            if (style.hairlines) drawLine(hairline, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            if (selected && style.selectionBar) drawRect(accent, size = Size(2.dp.toPx(), size.height))
        }
}
