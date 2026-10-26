package com.sonson.zettaiexplorer.data.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioArtTest {
    @Test
    fun onlyTheFirstFewKnownIdsAreAskedFor() {
        assertEquals(listOf(5L, 6L), AudioArt(listOf(0L, 5L, 6L, 7L, 8L), 2).songIds)
    }

    @Test
    fun aSongWithNoKnownIdAsksForNothing() {
        assertTrue(AudioArt(listOf(0L), 4).songIds.isEmpty())
    }
}
