package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicPageRemovalTest {
    @Test fun `a page moves up by the pages removed before it`() {
        assertEquals(5, pageAfterRemoval(8, setOf(1, 2, 7)))
        assertEquals(2, pageAfterRemoval(2, setOf(5)))
    }

    @Test fun `the reader stays on its page when it stayed`() {
        assertEquals(3, pageToShowAfterRemoval(5, setOf(0, 2), 8))
    }

    @Test fun `a removed page leaves the reader on the next page that stayed`() {
        // Pages 4 and 5 go: the old page 6 is now page 4, where the reader was.
        assertEquals(4, pageToShowAfterRemoval(4, setOf(4, 5), 8))
        assertEquals(4, pageToShowAfterRemoval(5, setOf(4, 5), 8))
    }

    @Test fun `removing the last pages leaves the reader on the new last page`() {
        assertEquals(5, pageToShowAfterRemoval(7, setOf(6, 7), 6))
    }

    @Test fun `marks on removed pages are dropped and the others renumbered`() {
        assertEquals(setOf(1, 4), setOf(2, 3, 6).afterRemoval(setOf(0, 3)))
    }

    @Test fun `a side set for a page follows that page`() {
        val own = ComicOverrides(pageSides = mapOf(2 to ComicSide.Left, 5 to ComicSide.Right))
        assertEquals(mapOf(3 to ComicSide.Right), own.afterRemoval(setOf(0, 2)).pageSides)
    }
}
