package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// "Ink" (see docs/DESIGN.md): the launcher icon's two colours and nothing else. Midnight ink on warm paper, square corners, and
// no colour code for the kinds of file: ink is the text, the icons and the accent, so selection is told by the tint and the bar
// on the left, not by a hue. Dark swaps them: paper on a deep midnight ground. Contrasts are guarded by InkContrastTest.

private val Paper = Color(0xFFF2F0EB)
private val Ink = Color(0xFF1B2433)
private val Slate = Color(0xFF5A6272)
private val Line = Color(0xFFD9D6CE)
private val Tint = Color(0xFFE6E4DD)
private val Brick = Color(0xFF9A3B24)

private val Ground = Color(0xFF121824)
private val Bone = Color(0xFFF2F0EB)
private val Mist = Color(0xFFA7AFBF)
private val Rule = Color(0xFF283245)
private val Dusk = Color(0xFF1D2636)
private val Clay = Color(0xFFE8957F)

private val InkLight = lightColorScheme(
    primary = Ink, onPrimary = Paper, primaryContainer = Tint, onPrimaryContainer = Ink,
    secondary = Slate, onSecondary = Paper, secondaryContainer = Tint, onSecondaryContainer = Ink,
    tertiary = Ink, onTertiary = Paper, tertiaryContainer = Tint, onTertiaryContainer = Ink,
    background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink,
    surfaceVariant = Tint, onSurfaceVariant = Slate, surfaceTint = Paper,
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Mist,
    outline = Color(0xFF7D8494), outlineVariant = Line, scrim = Ink,
    error = Brick, onError = Paper, errorContainer = Color(0xFFF1DDD5), onErrorContainer = Color(0xFF5C1F10),
    surfaceBright = Paper, surfaceDim = Color(0xFFE6E3DB),
    surfaceContainerLowest = Paper, surfaceContainerLow = Paper, surfaceContainer = Color(0xFFEDEBE5),
    surfaceContainerHigh = Tint, surfaceContainerHighest = Color(0xFFDFDDD5),
)

private val InkDark = darkColorScheme(
    primary = Bone, onPrimary = Ground, primaryContainer = Rule, onPrimaryContainer = Bone,
    secondary = Mist, onSecondary = Ground, secondaryContainer = Dusk, onSecondaryContainer = Bone,
    tertiary = Bone, onTertiary = Ground, tertiaryContainer = Rule, onTertiaryContainer = Bone,
    background = Ground, onBackground = Bone, surface = Ground, onSurface = Bone,
    surfaceVariant = Dusk, onSurfaceVariant = Mist, surfaceTint = Ground,
    inverseSurface = Bone, inverseOnSurface = Ground, inversePrimary = Ink,
    outline = Color(0xFF6C7587), outlineVariant = Rule, scrim = Color.Black,
    error = Clay, onError = Ground, errorContainer = Color(0xFF4A2418), onErrorContainer = Color(0xFFF1DDD5),
    surfaceBright = Color(0xFF283245), surfaceDim = Ground,
    surfaceContainerLowest = Ground, surfaceContainerLow = Color(0xFF161D2B), surfaceContainer = Color(0xFF1A2231),
    surfaceContainerHigh = Dusk, surfaceContainerHighest = Rule,
)

/** Medium weights carry the hierarchy (the logo is a heavy stroke), with the same four working sizes as Ma. */
private val InkTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.01.em),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.01.em),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.01.em),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.01.em),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.02.em),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.03.em),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.05.em),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.em),
)

private val InkLightTints = TypeTints(Ink, Ink, Ink, Ink, Ink, Slate, Ink)
private val InkDarkTints = TypeTints(Bone, Bone, Bone, Bone, Bone, Mist, Bone)

val InkStyle = UiStyle(
    rowHeight = 64.dp,
    rowHorizontalPadding = 16.dp,
    badgeSize = 40.dp,
    badgeCorner = 0.dp,
    gridCellMinSize = 104.dp,
    gridSpacing = 8.dp,
    badgeLook = BadgeLook.Caps,
    hairlines = true,
    selectionBar = true,
    lightColors = InkLight,
    darkColors = InkDark,
    lightTints = InkLightTints,
    darkTints = InkDarkTints,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(0.dp),
        small = RoundedCornerShape(0.dp),
        medium = RoundedCornerShape(0.dp),
        large = RoundedCornerShape(0.dp),
        extraLarge = RoundedCornerShape(0.dp),
    ),
    typography = InkTypography,
)
