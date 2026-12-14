package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicTest {
    @Test
    fun `pages follow the numbers in their names, not the characters`() {
        assertEquals(
            listOf("page1.jpg", "Page2.jpg", "page10.jpg", "page011.jpg"),
            comicPageNames(listOf("page10.jpg", "page011.jpg", "Page2.jpg", "page1.jpg")),
        )
    }

    @Test
    fun `chapters stay together`() {
        assertEquals(
            listOf("ch1/1.png", "ch1/2.png", "ch1 bonus/1.png", "ch2/1.png"),
            comicPageNames(listOf("ch2/1.png", "ch1 bonus/1.png", "ch1/2.png", "ch1/1.png")),
        )
    }

    @Test
    fun `only visible pictures are pages`() {
        assertEquals(
            listOf("a/1.webp"),
            comicPageNames(listOf("a/1.webp", "ComicInfo.xml", "__MACOSX/a/1.jpg", "a/.thumb.jpg", "a/", "notes.txt")),
        )
    }

    @Test
    fun `the landscape choice only applies to a landscape screen`() {
        assertEquals(ComicLayout.Sideways, comicLayout(ComicScroll.Paged, ComicLandscape.Strip, landscape = true))
        assertEquals(ComicLayout.Paged, comicLayout(ComicScroll.Paged, ComicLandscape.Strip, landscape = false))
        assertEquals(ComicLayout.Vertical, comicLayout(ComicScroll.Vertical, ComicLandscape.SameAsPortrait, landscape = true))
    }

    @Test
    fun `progress is unread, in progress or finished`() {
        assertEquals(null, progressAfter(null, 0, 10, now = 1))
        assertEquals(ComicProgress(4, 10, false, 1), progressAfter(null, 4, 10, now = 1))
        val finished = progressAfter(null, 9, 10, now = 2)!!
        assertEquals(true, finished.finished)
        assertEquals(0, finished.resumePage)
        // Opening a finished comic again on its first page does not make it unread; reading on does restart it.
        assertEquals(finished, progressAfter(finished, 0, 10, now = 3))
        assertEquals(3, progressAfter(finished, 3, 10, now = 4)!!.resumePage)
    }

    @Test
    fun `a cbz is a comic, whatever its case`() {
        assertEquals(FileType.Comic, fileTypeOf("Tome 1.CBZ", isDirectory = false))
    }

    @Test
    fun `what follows a comic is what comes after it in the list it was opened from`() {
        val list = listOf("a", "b", "c")
        assertEquals(listOf("b", "c"), comicsAfter(list, "a"))
        assertEquals(emptyList<String>(), comicsAfter(list, "c"))
        assertEquals(emptyList<String>(), comicsAfter(list, "elsewhere"))
    }
}
