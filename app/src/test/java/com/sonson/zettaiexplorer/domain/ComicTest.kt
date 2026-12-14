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
    fun `a comic left at its start or finished starts over`() {
        assertEquals(null, comicResumePage(0, 10))
        assertEquals(4, comicResumePage(4, 10))
        assertEquals(null, comicResumePage(9, 10))
    }

    @Test
    fun `a cbz is a comic, whatever its case`() {
        assertEquals(FileType.Comic, fileTypeOf("Tome 1.CBZ", isDirectory = false))
    }
}
