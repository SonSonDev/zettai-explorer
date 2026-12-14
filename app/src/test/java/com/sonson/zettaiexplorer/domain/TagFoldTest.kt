package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagFoldTest {
    private val long = (1..12).map { "artist:A rather long name $it" }
    private val usage = { tag: String -> tag.substringAfterLast(' ').toInt() }

    @Test
    fun `long names are listed, the most used five and the chosen ones`() {
        val fold = foldTags(long, usage, { it == long[0] }, expanded = false, query = "")

        assertTrue(fold.asList)
        assertFalse(fold.searchable)
        assertEquals(listOf(12, 11, 10, 9, 8, 1), fold.tags.map(usage))
        assertEquals(6, fold.hidden)
    }

    @Test
    fun `expanded, what is typed narrows them and the chosen one stays`() {
        val fold = foldTags(long, usage, { it == long[0] }, expanded = true, query = "NAME 12")

        assertTrue(fold.searchable)
        assertEquals(listOf(12, 1), fold.tags.map(usage))
        assertEquals(0, fold.hidden)
    }

    @Test
    fun `short names are chips and a few of them are not folded`() {
        val fold = foldTags(listOf("language:english", "language:french"), { 0 }, { false }, expanded = false, query = "")

        assertFalse(fold.asList)
        assertEquals(listOf("language:english", "language:french"), fold.tags)
        assertEquals(0, fold.hidden)
    }

    @Test
    fun `none keeps the comics without a tag of the namespace`() {
        val comics = listOf("a", "b").map { IndexedComic("/c/$it.cbz", 1, 1) }
        val tags = mapOf("/c/a.cbz" to listOf("artist:Aoi"), "/c/b.cbz" to listOf("color"))

        assertEquals(listOf("/c/b.cbz"), comicsWithTags(comics, tags, listOf(noTagOf("artist"))).map { it.path })
    }
}
