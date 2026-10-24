package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSortTest {
    private fun file(name: String, size: Long = 0, modified: Long = 0) =
        FileEntry("/$name", name, fileTypeOf(name, false), size, modified)

    private fun dir(name: String) = FileEntry("/$name", name, FileType.Folder, 0, 0)

    private fun List<FileEntry>.names(order: SortOrder) = sortedWith(order).map { it.name }

    @Test
    fun foldersComeFirstEvenWhenDescending() {
        val entries = listOf(file("a.txt"), dir("zeta"), file("b.txt"), dir("alpha"))
        assertEquals(listOf("alpha", "zeta", "a.txt", "b.txt"), entries.names(SortOrder()))
        assertEquals(listOf("zeta", "alpha", "b.txt", "a.txt"), entries.names(SortOrder(descending = true)))
    }

    @Test
    fun nameSortIgnoresCase() {
        val entries = listOf(file("banana.txt"), file("Apple.txt"), file("cherry.txt"))
        assertEquals(listOf("Apple.txt", "banana.txt", "cherry.txt"), entries.names(SortOrder()))
    }

    @Test
    fun sizeSortFallsBackToNameOnTies() {
        val entries = listOf(file("b", size = 5), file("a", size = 5), file("c", size = 1))
        assertEquals(listOf("c", "a", "b"), entries.names(SortOrder(SortKey.Size)))
    }

    @Test
    fun modifiedSortNewestFirstWhenDescending() {
        val entries = listOf(file("old", modified = 1), file("new", modified = 9))
        assertEquals(listOf("new", "old"), entries.names(SortOrder(SortKey.Modified, descending = true)))
    }

    @Test
    fun typeSortGroupsByKind() {
        val entries = listOf(file("x.pdf"), file("y.jpg"), file("z.apk"), file("w.bin"))
        assertEquals(listOf("y.jpg", "x.pdf", "z.apk", "w.bin"), entries.names(SortOrder(SortKey.Type)))
    }
}
