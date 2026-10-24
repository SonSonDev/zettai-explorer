package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class SortRuleTest {
    private val root = File("storage")
    private val destination = File(root, "Documents/Invoices")

    private fun entry(path: String, folder: Boolean = false) =
        FileEntry(File(root, path).path, File(path).name, if (folder) FileType.Folder else FileType.Pdf, 0, 0)

    private fun names(entries: List<FileEntry>) = entries.map { it.name }

    @Test
    fun matchesAlreadyInTheDestinationStayWhereTheyAre() {
        val matches = listOf(entry("Download/a.pdf"), entry("Documents/Invoices/b.pdf"), entry("Documents/Invoices/2024/c.pdf"))

        assertEquals(listOf("a.pdf"), names(movable(matches, destination)))
    }

    @Test
    fun aMatchInsideAnotherMatchGoesWithItsParent() {
        val matches = listOf(entry("Scans", folder = true), entry("Scans/a.pdf"), entry("Other/b.pdf"))

        assertEquals(listOf("Scans", "b.pdf"), names(movable(matches, destination)))
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotNested() {
        val matches = listOf(entry("Scans", folder = true), entry("Scans2/a.pdf"))

        assertEquals(listOf("Scans", "a.pdf"), names(movable(matches, destination)))
    }

    @Test
    fun aFolderNamedLikeTheDestinationPrefixIsNotInsideIt() {
        val matches = listOf(entry("Documents/Invoices2/a.pdf"))

        assertEquals(listOf("a.pdf"), names(movable(matches, destination)))
    }

    @Test
    fun aGoodDestinationHasNoProblem() {
        assertNull(checkDestination("Documents/Invoices"))
        assertNull(checkDestination(" /Documents/Invoices/ "))
        assertNull(checkDestination("Documents\\Invoices"))
    }

    @Test
    fun anEmptyDestinationIsRefused() {
        assertEquals(NameProblem.Empty, checkDestination("  "))
        assertEquals(NameProblem.Empty, checkDestination("/"))
    }

    @Test
    fun dotStepsAndEmptyStepsAreRefused() {
        assertEquals(NameProblem.ReservedDots, checkDestination("a/../b"))
        assertEquals(NameProblem.ReservedDots, checkDestination("./a"))
        assertEquals(NameProblem.ReservedDots, checkDestination("a//b"))
    }
}
