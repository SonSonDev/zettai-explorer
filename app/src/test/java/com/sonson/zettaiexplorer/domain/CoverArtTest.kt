package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CoverArtTest {
    @Test
    fun aSmallPictureIsNeverEnlarged() = assertEquals(PixelSize(300, 200), coverSize(300, 200))

    @Test
    fun aPictureOfExactlyTheLimitStays() = assertEquals(PixelSize(1000, 1000), coverSize(1000, 1000))

    @Test
    fun aLandscapeIsReducedByItsWidthKeepingItsShape() = assertEquals(PixelSize(1000, 500), coverSize(4000, 2000))

    @Test
    fun aPortraitIsReducedByItsHeight() = assertEquals(PixelSize(750, 1000), coverSize(3000, 4000))

    @Test
    fun aVeryThinPictureKeepsAtLeastOnePixel() = assertEquals(PixelSize(1000, 1), coverSize(100_000, 1))

    @Test
    fun twoReplacementsWithTheSameBytesAreEqual() {
        assertEquals(CoverEdit.Replace(byteArrayOf(1, 2)), CoverEdit.Replace(byteArrayOf(1, 2)))
        assertNotEquals(CoverEdit.Replace(byteArrayOf(1, 2)), CoverEdit.Replace(byteArrayOf(1, 3)))
    }
}
