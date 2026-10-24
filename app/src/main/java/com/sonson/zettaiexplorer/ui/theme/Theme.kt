package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tokens that vary between interface styles. Screens read these instead of hard-coding sizes,
 * so a new style (media-centred, colourful…) changes the look without touching screen code.
 */
data class UiStyle(
    val rowHeight: Dp,
    val rowHorizontalPadding: Dp,
    val badgeSize: Dp,
    val badgeCorner: Dp,
    val gridCellMinSize: Dp,
    val gridSpacing: Dp,
)

/** Style 1: sober and efficient (see docs/DESIGN.md). Row height stays >= 48 dp. */
val SoberStyle = UiStyle(
    rowHeight = 56.dp,
    rowHorizontalPadding = 16.dp,
    badgeSize = 40.dp,
    badgeCorner = 8.dp,
    gridCellMinSize = 104.dp,
    gridSpacing = 4.dp,
)

val LocalUiStyle = staticCompositionLocalOf { SoberStyle }

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F5FBF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FA),
    onPrimaryContainer = Color(0xFF0B2A5B),
    background = Color(0xFFFAFAFA),
    surface = Color(0xFFFAFAFA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC2FF),
    onPrimary = Color(0xFF0B2A5B),
    primaryContainer = Color(0xFF22406E),
    onPrimaryContainer = Color(0xFFDCE7FA),
    background = Color(0xFF121212),
    surface = Color(0xFF121212),
)

@Composable
fun ZettaiExplorerTheme(
    style: UiStyle = SoberStyle,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalUiStyle provides style) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            content = content,
        )
    }
}
