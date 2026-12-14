package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TagGroupsTest {
    @Test
    fun `groups by namespace in alphabetical order with the plain tags last`() {
        val groups = tagGroups(listOf("voyage", "parody:zelda", "artist:kuro", "color"), emptyMap())
        assertEquals(listOf("artist", "parody", ""), groups.map { it.namespace })
        assertEquals(listOf("color", "voyage"), groups.last().tags)
    }

    @Test
    fun `puts the most used tags of a group first, then by name`() {
        val usage = tagUsage(listOf(listOf("artist:mimo"), listOf("artist:mimo", "artist:big"), listOf("artist:zed")))
        val group = tagGroups(listOf("artist:zed", "artist:ann", "artist:big", "artist:mimo"), usage).single()
        assertEquals(listOf("artist:mimo", "artist:big", "artist:zed", "artist:ann"), group.tags)
    }
}
