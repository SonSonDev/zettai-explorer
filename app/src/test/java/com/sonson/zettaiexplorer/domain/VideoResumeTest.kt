package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoResumeTest {
    private val minute = 60_000L

    @Test
    fun aLongVideoLeftInTheMiddleIsRemembered() = assertEquals(30 * minute, resumePointFor(30 * minute, 60 * minute))

    @Test
    fun aShortClipIsNeverRemembered() = assertNull(resumePointFor(minute, 90_000L))

    @Test
    fun aVideoBarelyStartedStartsOver() = assertNull(resumePointFor(5_000L, 60 * minute))

    @Test
    fun aVideoSeenToTheEndStartsOver() {
        assertNull(resumePointFor(58 * minute, 60 * minute))
        assertEquals(56 * minute, resumePointFor(56 * minute, 60 * minute))
    }

    @Test
    fun theVideoRestartsAFewSecondsBack() {
        assertEquals(27_000L, resumeStartMs(30_000L))
        assertEquals(0L, resumeStartMs(1_000L))
    }

    @Test
    fun theListSurvivesBeingStored() {
        val list = listOf("/sdcard/a b.mp4" to 12_345L, "/sdcard/c.mkv" to 99L)
        assertEquals(list, decodeResumes(encodeResumes(list)))
        assertEquals(emptyList<Pair<String, Long>>(), decodeResumes(null))
        assertEquals(emptyList<Pair<String, Long>>(), decodeResumes("garbage\n\n12\t"))
    }

    @Test
    fun theNewestComesFirstAndAPathIsHeldOnce() {
        val list = withResume(withResume(emptyList(), "a", 1L), "b", 2L)
        assertEquals(listOf("b" to 2L, "a" to 1L), list)
        assertEquals(listOf("a" to 3L, "b" to 2L), withResume(list, "a", 3L))
    }

    @Test
    fun aNullPointForgetsThePath() = assertEquals(listOf("b" to 2L), withResume(listOf("a" to 1L, "b" to 2L), "a", null))

    @Test
    fun theOldestAreDroppedBeyondTheLimit() {
        var list = emptyList<Pair<String, Long>>()
        repeat(MaxResumes + 5) { list = withResume(list, "p$it", 10L) }
        assertEquals(MaxResumes, list.size)
        assertEquals("p${MaxResumes + 4}", list.first().first)
    }

    @Test
    fun aPathWithALineBreakIsNotKept() = assertEquals(emptyList<Pair<String, Long>>(), withResume(emptyList(), "a\nb", 10L))
}
