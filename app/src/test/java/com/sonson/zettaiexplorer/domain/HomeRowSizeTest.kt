package com.sonson.zettaiexplorer.domain

import org.junit.Test
import org.junit.Assert.assertEquals

class HomeRowSizeTest {
    @Test
    fun sixTilesAreNeverFiveAndOne() {
        assertEquals(3, homeRowSize(count = 6, maxAcross = 5))
        assertEquals(6, homeRowSize(count = 6, maxAcross = 6))
        assertEquals(3, homeRowSize(count = 6, maxAcross = 3))
    }

    @Test
    fun fourStorageTilesAreTwoByTwoOnAPhone() {
        assertEquals(2, homeRowSize(count = 4, maxAcross = 3))
    }

    @Test
    fun aCountWithNoEvenSplitKeepsTheWidestRow() {
        assertEquals(4, homeRowSize(count = 7, maxAcross = 4))
        assertEquals(1, homeRowSize(count = 3, maxAcross = 1))
    }

    @Test
    fun aRowNeverHoldsMoreThanFits() {
        assertEquals(1, homeRowSize(count = 6, maxAcross = 0))
        assertEquals(12, homeRowSize(count = 12, maxAcross = 40))
    }
}
