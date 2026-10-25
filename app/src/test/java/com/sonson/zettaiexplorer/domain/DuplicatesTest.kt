package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicatesTest {
    private fun group(vararg files: Pair<String, Long>) = DuplicateGroup(100, files.map { DuplicateFile(it.first, it.second) })

    @Test
    fun `the oldest copy is kept, then the shortest path, then the path`() {
        assertEquals("/b", group("/a/x" to 20L, "/b" to 10L, "/c" to 30L).oldest.path)
        assertEquals("/z", group("/a/long" to 10L, "/z" to 10L).oldest.path)
        assertEquals("/a", group("/b" to 10L, "/a" to 10L).oldest.path)
    }

    @Test
    fun `keeping the oldest selects every other copy of every group`() {
        val groups = listOf(group("/a" to 1L, "/b" to 2L, "/c" to 3L), group("/d" to 5L, "/e" to 4L))

        assertEquals(setOf("/b", "/c", "/d"), keepOldestSelection(groups))
    }

    @Test
    fun `the last copy of a group cannot be selected`() {
        val groups = listOf(group("/a" to 1L, "/b" to 2L, "/c" to 3L))

        val one = toggledDuplicate(groups, emptySet(), "/a")
        val two = toggledDuplicate(groups, one, "/b")
        val three = toggledDuplicate(groups, two, "/c")

        assertEquals(setOf("/a", "/b"), three)
        assertEquals(setOf("/b"), toggledDuplicate(groups, two, "/a"))
    }

    @Test
    fun `an unknown path changes nothing`() {
        assertEquals(setOf("/a"), toggledDuplicate(listOf(group("/a" to 1L, "/b" to 2L)), setOf("/a"), "/zzz"))
    }

    @Test
    fun `the space freed is the size times the copies`() {
        assertEquals(300L, group("/a" to 1L, "/b" to 2L, "/c" to 3L, "/d" to 4L).sizeOf(3))
    }
}
