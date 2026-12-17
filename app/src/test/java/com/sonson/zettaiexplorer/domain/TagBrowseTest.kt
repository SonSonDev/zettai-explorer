package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagBrowseTest {
    private val byPath = mapOf(
        "/a/Zed.jpg" to listOf("artist:Aoi", "color"),
        "/a/beta.cbz" to listOf("artist:Aoi", "color", "language:fr"),
        "/b/alpha.pdf" to listOf("artist:Aoi"),
        "/b/other.mp4" to listOf("color"),
    )

    @Test fun `with nothing picked every tag is counted and no file is listed`() {
        val browse = browseTags(byPath, emptySet())
        assertTrue(browse.paths.isEmpty())
        assertEquals(3, browse.counts["artist:Aoi"])
        assertEquals(3, browse.counts["color"])
        assertEquals(1, browse.counts["language:fr"])
    }

    @Test fun `one tag lists the items that carry it by file name ignoring case`() {
        val browse = browseTags(byPath, setOf("artist:Aoi"))
        assertEquals(listOf("/b/alpha.pdf", "/a/beta.cbz", "/a/Zed.jpg"), browse.paths)
    }

    @Test fun `several tags keep only the items that carry all of them and count what is left`() {
        val browse = browseTags(byPath, setOf("artist:Aoi", "color"))
        assertEquals(listOf("/a/beta.cbz", "/a/Zed.jpg"), browse.paths)
        assertEquals(2, browse.counts["color"])
        assertEquals(1, browse.counts["language:fr"])
        assertEquals(null, browse.counts["missing"])
    }

    @Test fun `tags that no remaining item carries are not counted`() {
        val browse = browseTags(byPath, setOf("language:fr"))
        assertEquals(listOf("/a/beta.cbz"), browse.paths)
        assertEquals(null, browse.counts["artist:Zed"])
        assertEquals(setOf("artist:Aoi", "color", "language:fr"), browse.counts.keys)
    }

    @Test fun `a combination nobody carries gives no result`() {
        assertTrue(browseTags(byPath, setOf("language:fr", "nothing")).paths.isEmpty())
    }
}
