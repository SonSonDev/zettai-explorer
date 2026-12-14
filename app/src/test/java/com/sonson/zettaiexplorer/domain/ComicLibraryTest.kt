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
    fun `reads only the folders chosen for the library`() =
        assertEquals(listOf("Secret"), list(ComicSort.Name, FolderScope(listOf("/s/Private"), emptyList())))
}
