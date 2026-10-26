package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sonson.zettaiexplorer.domain.FileType
import org.junit.Assert.assertTrue
import org.junit.Test

/** The contrast the Ink theme promises (docs/DESIGN.md): text at least 4.5:1, icons at least 3:1, light and dark, also on a selected row. */
class InkContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertAtLeast(minimum: Double, foreground: Color, background: Color, what: String) {
        val actual = ratio(foreground, background)
        assertTrue("$what: $actual is under $minimum", actual >= minimum)
    }

    private val modes = listOf(
        Triple("light", InkStyle.lightColors, InkStyle.lightTints),
        Triple("dark", InkStyle.darkColors, InkStyle.darkTints),
    )

    @Test
    fun textHasAtLeastFourPointFiveToOneOnTheGroundAndOnASelectedRow() {
        for ((mode, colors, _) in modes) {
            for (ground in listOf(colors.background, colors.secondaryContainer)) {
                assertAtLeast(4.5, colors.onSurface, ground, "$mode text")
                assertAtLeast(4.5, colors.onSurfaceVariant, ground, "$mode secondary text")
                assertAtLeast(4.5, colors.primary, ground, "$mode accent text (tags, links)")
            }
            assertAtLeast(4.5, colors.error, colors.background, "$mode error text")
            assertAtLeast(4.5, colors.onPrimary, colors.primary, "$mode text on the accent")
        }
    }

    @Test
    fun everyTypeIconHasAtLeastThreeToOneOnTheGroundAndOnASelectedRow() {
        for ((mode, colors, tints) in modes) {
            for (type in FileType.entries) {
                for (ground in listOf(colors.background, colors.secondaryContainer)) {
                    assertAtLeast(3.0, tints.of(type), ground, "$mode icon of $type")
                }
            }
        }
    }
}
