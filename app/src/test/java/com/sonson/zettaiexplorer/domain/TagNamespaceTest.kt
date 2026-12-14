package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TagNamespaceTest {
    @Test
    fun `a namespace keeps no space around its colon`() {
        assertEquals("artist:big-boss", cleanTagName(" #artist : big boss "))
        assertEquals("boss", cleanTagName(":boss"))
        assertEquals(null, cleanTagName("artist:"))
    }

    @Test
    fun `splits and lists namespaces`() {
        val tags = listOf("parody:x", "Artist:y", "artist:z", "plain")
        assertEquals(listOf("artist", "parody"), tagNamespaces(tags))
        assertEquals("y", tagValue("Artist:y"))
        assertEquals("", tagNamespace("plain"))
    }

    @Test
    fun `a bare value is created in the chosen namespace`() {
        assertEquals("artist:mimo", newTagName("mimo", "artist"))
        assertEquals("parody:x", newTagName("parody:x", "artist"))
        assertEquals("mimo", newTagName("mimo", null))
    }
}
