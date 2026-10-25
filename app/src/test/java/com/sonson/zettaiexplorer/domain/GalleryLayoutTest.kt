package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryLayoutTest {
    private fun assertNear(expected: Float, actual: Float) = assertEquals(expected, actual, 0.01f)

    // displayAspect -----------------------------------------------------------------------------------------------------

    @Test
    fun aspectIsWidthOverHeight() {
        assertNear(4f / 3f, displayAspect(4000, 3000, 0))
        assertNear(0.75f, displayAspect(3000, 4000, 0))
    }

    @Test
    fun aQuarterTurnSwapsTheSides() {
        assertNear(0.75f, displayAspect(4000, 3000, 90))
        assertNear(0.75f, displayAspect(4000, 3000, 270))
        assertNear(4f / 3f, displayAspect(4000, 3000, 180))
    }

    @Test
    fun aMissingSizeIsASquare() {
        assertEquals(1f, displayAspect(0, 0, 0), 0f)
        assertEquals(1f, displayAspect(-1, 100, 90), 0f)
    }

    @Test
    fun extremeShapesAreHeldBetweenPointFourAndThree() {
        assertEquals(3f, displayAspect(10_000, 100, 0), 0f)
        assertEquals(0.4f, displayAspect(100, 10_000, 0), 0f)
    }

    // mosaicRows --------------------------------------------------------------------------------------------------------

    private fun widthOf(row: MosaicRow, aspects: List<Float>, spacing: Float) =
        (row.start until row.start + row.count).sumOf { (aspects[it] * row.heightDp).toDouble() }.toFloat() + spacing * (row.count - 1)

    @Test
    fun everyRowButTheLastFillsTheWidthExactly() {
        val aspects = listOf(1.5f, 0.75f, 1f, 1.33f, 0.66f, 1.78f, 1f, 1f, 0.5f, 1.2f)

        val rows = mosaicRows(aspects, widthDp = 360f, targetHeightDp = 120f, spacingDp = 2f)

        assertTrue(rows.size > 1)
        rows.dropLast(1).forEach { assertNear(360f, widthOf(it, aspects, 2f)) }
    }

    @Test
    fun theRowsCoverEveryPictureOnceInOrder() {
        val aspects = List(23) { 0.5f + (it % 5) * 0.4f }

        val rows = mosaicRows(aspects, 360f, 120f, 2f)

        assertEquals(0, rows.first().start)
        rows.zipWithNext { a, b -> assertEquals(a.start + a.count, b.start) }
        assertEquals(aspects.size, rows.last().start + rows.last().count)
    }

    @Test
    fun theLastRowIsStretchedToTheWidthToo() {
        val aspects = List(8) { 1f }

        val rows = mosaicRows(aspects, 360f, 120f, 2f)

        assertEquals(listOf(3, 3, 2), rows.map { it.count })
        assertNear(360f, widthOf(rows.last(), aspects, 2f))
    }

    @Test
    fun aLastRowThatWouldBeTooTallStopsAtTheCapAndLeavesRoom() {
        val aspects = List(7) { 1f }

        val rows = mosaicRows(aspects, 360f, 120f, 2f)

        assertEquals(listOf(3, 3, 1), rows.map { it.count })
        assertEquals(288f, rows.last().heightDp, 0.001f)
        assertTrue(widthOf(rows.last(), aspects, 2f) < 360f)
    }

    @Test
    fun rowsStayCloseToTheTargetOrHigher() {
        val rows = mosaicRows(List(12) { 1.2f }, 360f, 120f, 2f)

        assertTrue(rows.dropLast(1).all { it.heightDp >= 120f * 0.9f })
    }

    @Test
    fun aTallThinPictureDoesNotJoinARowWhereItWouldBeASliver() {
        // Two squares fill a row at 179 dp; the 0.4 picture would only be 59 dp wide beside them, so it starts the next row.
        val aspects = listOf(1f, 1f, 0.4f, 1f, 1f, 1f)

        val rows = mosaicRows(aspects, 360f, 120f, 2f)

        assertEquals(2, rows.first().count)
        assertEquals(2, rows[1].start)
    }

    @Test
    fun aSinglePanoramaMakesItsOwnRowAtTheWidthOfTheScreen() {
        val rows = mosaicRows(listOf(3f, 3f), widthDp = 300f, targetHeightDp = 100f, spacingDp = 0f)

        assertEquals(listOf(MosaicRow(0, 1, 100f), MosaicRow(1, 1, 100f)), rows)
    }

    @Test
    fun nothingToLayOutMakesNoRows() {
        assertTrue(mosaicRows(emptyList(), 360f, 120f, 2f).isEmpty())
        assertTrue(mosaicRows(listOf(1f), 0f, 120f, 2f).isEmpty())
    }

    // groupIndexAt ------------------------------------------------------------------------------------------------------

    @Test
    fun anItemBelongsToTheDayWhoseItemsItIsAmong() {
        val sizes = listOf(4, 3, 5) // a header and three pictures, a header and two, a header and four

        assertEquals(listOf(0, 0, 0, 0, 1, 1, 1, 2, 2, 2, 2, 2), (0..11).map { groupIndexAt(it, sizes) })
    }

    @Test
    fun anIndexPastTheEndIsTheLastDayAndNoDayGivesZero() {
        assertEquals(1, groupIndexAt(99, listOf(3, 3)))
        assertEquals(0, groupIndexAt(5, emptyList()))
    }

    // density -----------------------------------------------------------------------------------------------------------

    @Test
    fun denserMeansSmallerCellsAndShorterRows() {
        assertEquals(78f, GalleryDensity.Dense.cellMinDp(104f), 0.01f)
        assertEquals(104f, GalleryDensity.Normal.cellMinDp(104f), 0.01f)
        assertEquals(156f, GalleryDensity.Roomy.cellMinDp(104f), 0.01f)
        assertTrue(GalleryDensity.Dense.rowHeightDp < GalleryDensity.Normal.rowHeightDp)
        assertTrue(GalleryDensity.Normal.rowHeightDp < GalleryDensity.Roomy.rowHeightDp)
    }
}
