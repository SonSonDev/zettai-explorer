package com.sonson.zettaiexplorer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sonson.zettaiexplorer.domain.FileType
import org.junit.Assert.assertTrue
import org.junit.Test

/** The contrast the Ma theme promises (docs/DESIGN.md): text at least 4.5:1, icons and other graphics at least 3:1, light and dark. */
class MaContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertAtLeast(minimum: Double, foreground: Color, background: Color, what: String) {
        val actual = ratio(foreground, background)
        assertTrue("$what: $actual is under $minimum", actual >= minimum)
    }

    private val modes = listOf(
        Triple("light", MaStyle.lightColors, MaStyle.lightTints),
        Triple("dark", MaStyle.darkColors, MaStyle.darkTints),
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

    @Test
    fun theKindsOfFileAreToldApartByTheirTints() {
        for ((mode, _, tints) in modes) {
            val distinct = listOf(FileType.Folder, FileType.Image, FileType.Video, FileType.Audio, FileType.Pdf, FileType.Apk, FileType.Other).map { tints.of(it) }
            assertTrue("$mode tints must all differ", distinct.toSet().size == distinct.size)
        }
    }

    @Test
    fun aGifSharesTheImageIconAndTint() {
        for ((_, _, tints) in modes) {
            assertTrue(tints.of(FileType.Gif) == tints.of(FileType.Image))
        }
    }
}
