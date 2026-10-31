package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TrimBarTest {
    @Test
    fun aFrameLastsTheInverseOfTheRateOrAThirtiethOfASecond() {
        assertEquals(33L, frameStepMs(null))
        assertEquals(33L, frameStepMs(-1f)) // Media3's "unknown"
        assertEquals(42L, frameStepMs(24f))
        assertEquals(17L, frameStepMs(60f))
    }

    @Test
    fun timeAndPositionConvertBothWaysAndStayInsideTheBar() {
        assertEquals(250f, trimX(2_500L, 10_000L, 1_000f), 0.001f)
        assertEquals(0f, trimX(5L, 0L, 1_000f), 0.001f)
        assertEquals(1_000f, trimX(99_999L, 10_000L, 1_000f), 0.001f)
        assertEquals(2_500L, trimMs(250f, 1_000f, 10_000L))
        assertEquals(0L, trimMs(-40f, 1_000f, 10_000L))
        assertEquals(10_000L, trimMs(1_400f, 1_000f, 10_000L))
        assertEquals(0L, trimMs(10f, 0f, 10_000L))
    }

    @Test
    fun aTouchTakesTheHandleInReachOtherwiseThePlayhead() {
        assertEquals(TrimTarget.Start, trimTouch(110f, 100f, 400f, 30f))
        assertEquals(TrimTarget.End, trimTouch(380f, 100f, 400f, 30f))
        assertEquals(TrimTarget.Position, trimTouch(250f, 100f, 400f, 30f))
    }

    @Test
    fun whenTheHandlesAreCloseTheSideOfTheTouchDecides() {
        assertEquals(TrimTarget.Start, trimTouch(190f, 200f, 210f, 30f))
        assertEquals(TrimTarget.End, trimTouch(215f, 200f, 210f, 30f))
    }

    private val edit = VideoEdit(startMs = 1_000L, endMs = 4_000L)

    @Test
    fun theStartMovesByPicturesAndThePictureShownFollowsIt() {
        val step = nudged(TrimTarget.Start, 3, 33L, edit, positionMs = 0L, durationMs = 10_000L)
        assertEquals(1_099L, step.edit.startMs)
        assertEquals(4_000L, step.edit.endOf(10_000L))
        assertEquals(1_099L, step.positionMs)
    }

    @Test
    fun theEndMovesBackAndStaysApartFromTheStart() {
        val back = nudged(TrimTarget.End, -2, 33L, edit, 0L, 10_000L)
        assertEquals(3_934L, back.edit.endOf(10_000L))
        assertEquals(3_934L, back.positionMs)

        val squeezed = nudged(TrimTarget.End, -1_000, 33L, edit, 0L, 10_000L)
        assertEquals(1_000L + MinClipMillis, squeezed.edit.endOf(10_000L))
    }

    @Test
    fun theEndAtTheVeryEndStaysThereAndIsStoredAsNoEnd() {
        val step = nudged(TrimTarget.End, 5, 33L, VideoEdit(endMs = 9_900L), 0L, 10_000L)
        assertEquals(10_000L, step.edit.endOf(10_000L))
        assertEquals(null, step.edit.endMs)
    }

    @Test
    fun thePlayheadMovesWithoutTouchingTheTrimAndStaysInTheVideo() {
        val forward = nudged(TrimTarget.Position, 1, 33L, edit, 2_000L, 10_000L)
        assertEquals(edit, forward.edit)
        assertEquals(2_033L, forward.positionMs)

        assertEquals(0L, nudged(TrimTarget.Position, -5, 33L, edit, 100L, 10_000L).positionMs)
        assertEquals(10_000L, nudged(TrimTarget.Position, 5, 33L, edit, 9_950L, 10_000L).positionMs)
    }
}
