package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicLibraryTest {
    private fun comic(path: String, modified: Long = 0) = IndexedComic(path, 1, modified)

    private val all = listOf(
        comic("/s/Books/Saga 10.cbz", modified = 1),
        comic("/s/Books/Saga 2.CBZ", modified = 3),
        comic("/s/Books/notes.zip"),
        comic("/s/.trash/x/Old.cbz"),
        comic("/s/Private/Secret.cbz"),
        comic("/s/Books/Gone.cbz"),
    )

    private fun list(sort: ComicSort, scope: FolderScope = FolderScope(emptyList(), listOf("/s/Private"))) =
        comicLibrary(all, scope, sort) { !it.endsWith("Gone.cbz") }.map { it.title }

    @Test
    fun `lists the visible cbz files by natural name`() = assertEquals(listOf("Saga 2", "Saga 10"), list(ComicSort.Name))

    @Test
    fun `lists the newest first by date`() = assertEquals(listOf("Saga 2", "Saga 10"), list(ComicSort.Date))

    @Test
    fun `lists the comics in progress the last read first`() {
        val wall = listOf(comic("/s/a.cbz"), comic("/s/b.cbz"), comic("/s/c.cbz"), comic("/s/d.cbz"))
        val progress = mapOf(
            "/s/a.cbz" to ComicProgress(1, 9, false, readAt = 1),
            "/s/b.cbz" to ComicProgress(8, 9, true, readAt = 9),
            "/s/c.cbz" to ComicProgress(2, 9, false, readAt = 5),
        )
        assertEquals(listOf("c", "a"), comicsOfStatus(wall, progress, ComicStatus.InProgress).map { it.title })
    }

    @Test
    fun `narrows to the comics carrying every chosen tag`() {
        val wall = listOf(comic("/s/a.cbz"), comic("/s/b.cbz"))
        val tags = mapOf("/s/a.cbz" to listOf("artist:x", "color"), "/s/b.cbz" to listOf("color"))
        assertEquals(listOf("a", "b"), comicsWithTags(wall, tags, emptyList()).map { it.title })
        assertEquals(listOf("a"), comicsWithTags(wall, tags, listOf("Artist:X", "color")).map { it.title })
    }

    @Test
    fun `shows the comics of one reading state`() {
        val wall = listOf(comic("/s/a.cbz"), comic("/s/b.cbz"), comic("/s/c.cbz"))
        val progress = mapOf("/s/a.cbz" to ComicProgress(1, 9, false, 1), "/s/b.cbz" to ComicProgress(8, 9, true, 2))
        fun titles(status: ComicStatus) = comicsOfStatus(wall, progress, status).map { it.title }
        assertEquals(listOf("a", "b", "c"), titles(ComicStatus.All))
        assertEquals(listOf("a"), titles(ComicStatus.InProgress))
        assertEquals(listOf("c"), titles(ComicStatus.Unread))
        assertEquals(listOf("b"), titles(ComicStatus.Read))
    }

    @Test
    fun `a short title leaves out what is in brackets and the spaces around it`() {
        assertEquals("My title", shortTitle("[Studio (Artist)] My title (Parody) {v2} [English]"))
        assertEquals("A B", shortTitle("  A  (x)  B  【y】（z）"))
        // Nothing left, or a bracket never closed: the text stays.
        assertEquals("[Artist]", shortTitle("[Artist]"))
        assertEquals("Title (part", shortTitle("Title (part"))
        assertEquals("a) b", shortTitle("a) b"))
        assertEquals("A c]", shortTitle("A (b [x) c]"))
    }

    @Test
    fun `short titles are what the wall is ordered by`() {
        val wall = listOf(comic("/s/[Zed] Apple.cbz"), comic("/s/[Ann] Pear.cbz"))
        val listed = comicLibrary(wall, FolderScope(emptyList(), emptyList()), ComicSort.Name, shortTitles = true) { true }
        assertEquals(listOf("Apple", "Pear"), listed.map { it.title })
    }

    @Test
    fun `reads only the folders chosen for the library`() =
        assertEquals(listOf("Secret"), list(ComicSort.Name, FolderScope(listOf("/s/Private"), emptyList())))
}
