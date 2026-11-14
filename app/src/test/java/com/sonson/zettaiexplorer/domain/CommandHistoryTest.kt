package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandHistoryTest {
    private fun history(vararg lines: String) = CommandHistory().apply { lines.forEach(::add) }

    @Test
    fun anEmptyHistoryRecallsNothing() {
        val history = CommandHistory()
        assertNull(history.older())
        assertNull(history.newer())
    }

    @Test
    fun olderWalksBackAndStopsAtTheOldest() {
        val history = history("a", "b", "c")
        assertEquals("c", history.older())
        assertEquals("b", history.older())
        assertEquals("a", history.older())
        assertNull(history.older())
    }

    @Test
    fun newerWalksForwardThenClearsTheField() {
        val history = history("a", "b")
        history.older()
        history.older()
        assertEquals("b", history.newer())
        assertEquals("", history.newer())
        assertNull(history.newer())
    }

    @Test
    fun runningALineStartsAgainFromTheNewest() {
        val history = history("a", "b")
        history.older()
        history.older()
        history.add("c")
        assertEquals("c", history.older())
    }

    @Test
    fun aRepeatedLineAndABlankOneAreNotKept() {
        val history = history("a", "a", " ")
        assertEquals("a", history.older())
        assertNull(history.older())
    }

    @Test
    fun onlyTheLastLinesAreKept() {
        val history = CommandHistory(limit = 2)
        listOf("a", "b", "c").forEach(history::add)
        assertEquals("c", history.older())
        assertEquals("b", history.older())
        assertNull(history.older())
    }
}
