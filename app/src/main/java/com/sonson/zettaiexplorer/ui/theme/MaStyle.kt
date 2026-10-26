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

// "Ma" (see docs/DESIGN.md): paper and ink, one indigo accent, hairline rules, near-square corners, spaced capitals for types.
// Light is the paper variant, dark is the sumi (ink) variant; both follow the phone's setting. Contrast ratios computed on
// 2026-10-25: ink on paper 15.7, stone on paper 5.1 (4.7 on the tint), indigo on paper 8.4, paper on indigo 8.4, error on paper
// 6.3; dark: ink 14.8, stone 6.8, accent 8.0. The hairline colour is decorative (1.3), never the only sign of a state.

private val Paper = Color(0xFFF7F4EE)
private val Ink = Color(0xFF1C1B19)
private val Stone = Color(0xFF6B6760)
private val Line = Color(0xFFDDD8CE)
private val Tint = Color(0xFFEFEBE2)
private val Indigo = Color(0xFF2E4A62)
private val Brick = Color(0xFF9A3B24)

private val Ground = Color(0xFF161513)
private val Bone = Color(0xFFECE7DD)
private val Ash = Color(0xFFA39E94)
private val Rule = Color(0xFF2A2825)
private val Dusk = Color(0xFF23211F)
private val Mist = Color(0xFF8FB0CC)
private val Clay = Color(0xFFE8957F)

private val MaLight = lightColorScheme(
    primary = Indigo, onPrimary = Paper, primaryContainer = Tint, onPrimaryContainer = Ink,
    secondary = Stone, onSecondary = Paper, secondaryContainer = Tint, onSecondaryContainer = Ink,
    tertiary = Indigo, onTertiary = Paper, tertiaryContainer = Tint, onTertiaryContainer = Ink,
    background = Paper, onBackground = Ink, surface = Paper, onSurface = Ink,
    surfaceVariant = Tint, onSurfaceVariant = Stone, surfaceTint = Paper,
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Mist,
    outline = Color(0xFF8A857C), outlineVariant = Line, scrim = Ink,
    error = Brick, onError = Paper, errorContainer = Color(0xFFF1DDD5), onErrorContainer = Color(0xFF5C1F10),
    surfaceBright = Paper, surfaceDim = Color(0xFFE9E5DB),
    surfaceContainerLowest = Paper, surfaceContainerLow = Paper, surfaceContainer = Color(0xFFF3F0E8),
    surfaceContainerHigh = Tint, surfaceContainerHighest = Color(0xFFEAE5DA),
)

private val MaDark = darkColorScheme(
    primary = Mist, onPrimary = Ground, primaryContainer = Rule, onPrimaryContainer = Bone,
    secondary = Ash, onSecondary = Ground, secondaryContainer = Dusk, onSecondaryContainer = Bone,
    tertiary = Mist, onTertiary = Ground, tertiaryContainer = Rule, onTertiaryContainer = Bone,
    background = Ground, onBackground = Bone, surface = Ground, onSurface = Bone,
    surfaceVariant = Dusk, onSurfaceVariant = Ash, surfaceTint = Ground,
    inverseSurface = Bone, inverseOnSurface = Ground, inversePrimary = Indigo,
    outline = Color(0xFF6F6B63), outlineVariant = Rule, scrim = Color.Black,
    error = Clay, onError = Ground, errorContainer = Color(0xFF4A2418), onErrorContainer = Color(0xFFF1DDD5),
    surfaceBright = Color(0xFF2A2825), surfaceDim = Ground,
    surfaceContainerLowest = Ground, surfaceContainerLow = Color(0xFF1A1917), surfaceContainer = Color(0xFF1E1C1A),
    surfaceContainerHigh = Dusk, surfaceContainerHighest = Rule,
)

/** Four working sizes (title, name, details, label) plus the spaced small capitals of the type badges. */
private val MaTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.02.em),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.02.em),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.02.em),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.01.em),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.01.em),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.02.em),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.04.em),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.06.em),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.12.em),
)

// Soft colours for the icons of the kinds of file: ochre folders, moss images, plum videos, indigo documents, teal packages, stone
// for the rest. Contrast against the paper 4.2 to 8.4, against the ground 6.8 to 9.2.
private val MaLightTints = TypeTints(
    folder = Color(0xFF8C6A1F), image = Color(0xFF4F6B3F), video = Color(0xFF6B3F5E),
    document = Color(0xFF2E4A62), apk = Color(0xFF2F6B66), other = Color(0xFF6B6760), audio = Color(0xFF9A4A32),
)

private val MaDarkTints = TypeTints(
    folder = Color(0xFFD9B26A), image = Color(0xFF9DBF8A), video = Color(0xFFC79AB8),
    document = Color(0xFF8FB0CC), apk = Color(0xFF7FC4BC), other = Color(0xFFA39E94), audio = Color(0xFFE0967A),
)

val MaStyle = UiStyle(
    rowHeight = 64.dp, // more air than the sober 56 dp: the space comes from the row, never from hiding an action
    rowHorizontalPadding = 16.dp,
    badgeSize = 40.dp, // name column starts at 16 + 40 + 16 = 72 dp, the line the whole screen aligns on
    badgeCorner = 2.dp,
    gridCellMinSize = 104.dp,
    gridSpacing = 8.dp,
    badgeLook = BadgeLook.Caps,
    hairlines = true,
    selectionBar = true,
    lightColors = MaLight,
    darkColors = MaDark,
    lightTints = MaLightTints,
    darkTints = MaDarkTints,
    shapes = Shapes(
        extraSmall = RoundedCornerShape(2.dp),
        small = RoundedCornerShape(2.dp),
        medium = RoundedCornerShape(2.dp),
        large = RoundedCornerShape(4.dp),
        extraLarge = RoundedCornerShape(4.dp),
    ),
    typography = MaTypography,
)
