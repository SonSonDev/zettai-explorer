package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoPlaybackTest {
    @Test
    fun theSpeedsRunFromSlowToFastAndIncludeNormal() {
        assertEquals(PlaybackSpeeds.sorted(), PlaybackSpeeds)
        assert(1f in PlaybackSpeeds)
    }

    @Test
    fun aDragUpRaisesTheLevelAndADragDownLowersIt() {
        assertEquals(0.6f, levelAfterDrag(0.5f, 0.07f), 0.001f)
        assertEquals(0.4f, levelAfterDrag(0.5f, -0.07f), 0.001f)
    }

    @Test
    fun theLevelNeverLeavesZeroToOne() {
        assertEquals(1f, levelAfterDrag(0.9f, 0.5f), 0f)
        assertEquals(0f, levelAfterDrag(0.1f, -0.5f), 0f)
    }

    @Test
    fun aStrokeAcrossMostOfTheScreenGoesFromNothingToFull() = assertEquals(1f, levelAfterDrag(0f, 0.7f), 0.001f)

    @Test
    fun aPinchAsksForFillWhenItSpreadsAndFitWhenItCloses() {
        assertEquals(VideoFit.Fill, fitAfterPinch(1.3f))
        assertEquals(VideoFit.Fit, fitAfterPinch(0.7f))
    }

    @Test
    fun aSmallPinchAsksForNothing() {
        assertNull(fitAfterPinch(1.05f))
        assertNull(fitAfterPinch(0.95f))
        assertNull(fitAfterPinch(1f))
    }

    @Test
    fun speedsAreWrittenWithoutTrailingZeros() {
        assertEquals("1×", speedLabel(1f))
        assertEquals("2×", speedLabel(2f))
        assertEquals("0.5×", speedLabel(0.5f))
        assertEquals("1.25×", speedLabel(1.25f))
        assertEquals("0.75×", speedLabel(0.75f))
    }

    @Test
    fun aLevelIsAWholePercentage() {
        assertEquals(60, levelPercent(0.6f))
        assertEquals(0, levelPercent(-1f))
        assertEquals(100, levelPercent(3f))
    }
}
