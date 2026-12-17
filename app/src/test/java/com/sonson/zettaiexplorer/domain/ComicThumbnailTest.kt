package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicThumbnailTest {
    @Test
    fun `a tall page is cut down to the longest side and keeps its shape`() {
        assertEquals(280 to 400, thumbnailSize(1400, 2000, 400))
    }

    @Test
    fun `a wide page is limited on its width`() {
        assertEquals(400 to 250, thumbnailSize(3200, 2000, 400))
    }

    @Test
    fun `a small page is never enlarged`() {
        assertEquals(200 to 300, thumbnailSize(200, 300, 400))
    }

    @Test
    fun `a very thin page keeps at least one pixel`() {
        assertEquals(1 to 400, thumbnailSize(2, 4000, 400))
    }
}
