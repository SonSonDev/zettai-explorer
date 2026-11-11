package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionSizeTest {
    private fun file(name: String, size: Long) = FileEntry("/s/$name", name, FileType.Image, size, 0)
    private val folder = FileEntry("/s/dir", "dir", FileType.Folder, 0, 0)
    private val entries = listOf(file("a", 100), file("b", 250), folder)

    @Test
    fun filesAreAddedUp() = assertEquals(350L, selectedBytes(entries, setOf("/s/a", "/s/b")))

    @Test
    fun onlyTheSelectedOnesCount() = assertEquals(250L, selectedBytes(entries, setOf("/s/b")))

    @Test
    fun aFolderInTheSelectionGivesNoSize() = assertNull(selectedBytes(entries, setOf("/s/a", "/s/dir")))

    @Test
    fun nothingSelectedGivesNoSize() = assertNull(selectedBytes(entries, emptySet()))
}
