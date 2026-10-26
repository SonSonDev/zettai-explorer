package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice

/** How the type of a file is drawn at the start of a row. */
enum class BadgeLook {
    /** A filled tile holding the type label (the sober style). */
    Tile,

    /** Spaced capitals with no tile, a thin line for folders; images and videos keep their small thumbnail (the Ma style). */
    Caps,
}

/**
 * Everything that varies between interface themes: sizes the screens read, how rows are drawn, and the colours, shapes and
 * type scale handed to Material. Screens read the sizes and flags from [LocalUiStyle] and never hard-code them, so a new theme
 * changes the look without touching screen code (see docs/DESIGN.md).
 */
data class UiStyle(
    val rowHeight: Dp,
    val rowHorizontalPadding: Dp,
    val badgeSize: Dp,
    val badgeCorner: Dp,
    val gridCellMinSize: Dp,
    val gridSpacing: Dp,
    val badgeLook: BadgeLook,
    /** Thin rules between rows instead of relying on spacing alone. */
    val hairlines: Boolean,
    /** A selected row also gets a thin bar of the accent colour on its left edge. */
    val selectionBar: Boolean,
    val lightColors: ColorScheme,
    val darkColors: ColorScheme,
    /** Icon colours per kind of file, for light and dark. */
    val lightTints: TypeTints,
    val darkTints: TypeTints,
    val shapes: Shapes,
    val typography: Typography,
)

/** The first, plainer theme: Material defaults with a blue accent (see docs/DESIGN.md). Row height stays >= 48 dp. */
val SoberStyle = UiStyle(
    rowHeight = 56.dp,
    rowHorizontalPadding = 16.dp,
    badgeSize = 40.dp,
    badgeCorner = 8.dp,
    gridCellMinSize = 104.dp,
    gridSpacing = 4.dp,
    badgeLook = BadgeLook.Tile,
    hairlines = false,
    selectionBar = false,
    lightColors = lightColorScheme(
        primary = Color(0xFF1F5FBF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCE7FA),
        onPrimaryContainer = Color(0xFF0B2A5B),
        background = Color(0xFFFAFAFA),
        surface = Color(0xFFFAFAFA),
    ),
    darkColors = darkColorScheme(
        primary = Color(0xFF9CC2FF),
        onPrimary = Color(0xFF0B2A5B),
        primaryContainer = Color(0xFF22406E),
        onPrimaryContainer = Color(0xFFDCE7FA),
        background = Color(0xFF121212),
        surface = Color(0xFF121212),
    ),
    // The sober theme keeps its icons neutral: one grey, no colour code.
    lightTints = TypeTints(Color(0xFF49454F), Color(0xFF49454F), Color(0xFF49454F), Color(0xFF49454F), Color(0xFF49454F), Color(0xFF49454F), Color(0xFF49454F)),
    darkTints = TypeTints(Color(0xFFCAC4D0), Color(0xFFCAC4D0), Color(0xFFCAC4D0), Color(0xFFCAC4D0), Color(0xFFCAC4D0), Color(0xFFCAC4D0), Color(0xFFCAC4D0)),
    shapes = Shapes(),
    typography = Typography(),
)

val LocalUiStyle = staticCompositionLocalOf { SoberStyle }

/** The style a [ThemeChoice] stands for. */
fun ThemeChoice.style(): UiStyle = when (this) {
    ThemeChoice.Ma -> MaStyle
    ThemeChoice.Sober -> SoberStyle
    ThemeChoice.Ink -> InkStyle
}

/** The bundled Latin subset of Zen Kaku Gothic New (regular and medium), or null to keep the phone's font. */
private val ZenKakuFamily = FontFamily(
    Font(R.font.zen_kaku_gothic_new_regular, FontWeight.Normal),
    Font(R.font.zen_kaku_gothic_new_medium, FontWeight.Medium),
)

private fun FontChoice.family(): FontFamily? = when (this) {
    FontChoice.ZenKaku -> ZenKakuFamily
    FontChoice.System -> null
}

/** Every text style of [this] set in [family]. */
private fun Typography.withFamily(family: FontFamily): Typography {
    fun TextStyle.f() = copy(fontFamily = family)
    return Typography(
        displayLarge = displayLarge.f(), displayMedium = displayMedium.f(), displaySmall = displaySmall.f(),
        headlineLarge = headlineLarge.f(), headlineMedium = headlineMedium.f(), headlineSmall = headlineSmall.f(),
        titleLarge = titleLarge.f(), titleMedium = titleMedium.f(), titleSmall = titleSmall.f(),
        bodyLarge = bodyLarge.f(), bodyMedium = bodyMedium.f(), bodySmall = bodySmall.f(),
        labelLarge = labelLarge.f(), labelMedium = labelMedium.f(), labelSmall = labelSmall.f(),
    )
}

@Composable
fun ZettaiExplorerTheme(
    appearance: Appearance = Appearance(),
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val style = appearance.theme.style()
    val family = appearance.font.family()
    val typography = remember(style, family) { family?.let { style.typography.withFamily(it) } ?: style.typography }
    CompositionLocalProvider(LocalUiStyle provides style, LocalTypeTints provides if (darkTheme) style.darkTints else style.lightTints) {
        MaterialTheme(
            colorScheme = if (darkTheme) style.darkColors else style.lightColors,
            shapes = style.shapes,
            typography = typography,
        ) {
            // The app has no Surface at its root, so text and icons outside one would stay black: unreadable on a dark background.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
