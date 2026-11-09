package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ArchivePathsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun normalisesSeparatorsAndDotSteps() {
        assertEquals("a/b/c.txt", normalizedEntryPath("a\\b/./c.txt"))
        assertEquals("a/b", normalizedEntryPath("/a/b/"))
    }

    @Test
    fun refusesEmptyParentAndNulPaths() {
        assertNull(normalizedEntryPath(""))
        assertNull(normalizedEntryPath("/"))
        assertNull(normalizedEntryPath("../x"))
        assertNull(normalizedEntryPath("a/../../x"))
        assertNull(normalizedEntryPath("a\\..\\x"))
        assertNull(normalizedEntryPath("a\u0000b"))
    }

    @Test
    fun aDestinationStaysInsideTheRoot() {
        val root = temp.newFolder("out")
        assertEquals(File(root.canonicalFile, "a/b.txt"), safeDestination(root, "a/b.txt"))
        assertNotNull(safeDestination(root, "/etc/passwd")) // absolute: read as relative, so it lands inside
        assertTrue(safeDestination(root, "/etc/passwd")!!.path.startsWith(root.canonicalPath))
        assertNull(safeDestination(root, "../evil.txt"))
        assertNull(safeDestination(root, "a/../../evil.txt"))
    }

    private fun entry(path: String, dir: Boolean = false, size: Long = 1, time: Long = 0) = ArchiveEntry(path, dir, size, time)

    @Test
    fun listsTheChildrenOfAFolderIncludingImpliedFolders() {
        val entries = listOf(
            entry("readme.txt", size = 10),
            entry("docs/a.md", size = 5, time = 100),
            entry("docs/deep/b.md", size = 7, time = 300),
            entry("Zeta", dir = true),
            entry("alpha.txt", size = 3),
        )
        val root = archiveChildren(entries, "")
        assertEquals(listOf("docs", "Zeta", "alpha.txt", "readme.txt"), root.map { it.name })
        assertTrue(root.first { it.name == "docs" }.isDirectory)
        assertEquals(300L, root.first { it.name == "docs" }.modifiedMillis)
        val docs = archiveChildren(entries, "docs")
        assertEquals(listOf("deep", "a.md"), docs.map { it.name })
        assertEquals("docs/a.md", docs.last().path)
        assertEquals(listOf("b.md"), archiveChildren(entries, "docs/deep").map { it.name })
    }

    @Test
    fun anUnsafeEntryIsNeverListed() {
        val rows = archiveChildren(listOf(ArchiveEntry("../evil", false, 1, 0, unsafe = true), entry("ok.txt")), "")
        assertEquals(listOf("ok.txt"), rows.map { it.name })
    }

    @Test
    fun aSelectedItemLandsAtTheTopUnderItsOwnName() {
        val selected = setOf("docs/deep", "readme.txt")
        assertEquals("deep/b.md", relativeToSelection("docs/deep/b.md", selected))
        assertEquals("deep", relativeToSelection("docs/deep", selected))
        assertEquals("readme.txt", relativeToSelection("readme.txt", selected))
        assertNull(relativeToSelection("docs/a.md", selected))
        assertTrue(isSelectedOrInside("docs/deep/b.md", selected))
        assertTrue(!isSelectedOrInside("docs/deeper/b.md", selected))
    }

    @Test
    fun namesTheFolderAndTheZip() {
        assertEquals("photos", extractionFolderName("photos.zip"))
        assertEquals("backup", extractionFolderName("backup.tar.gz"))
        assertEquals("archive", extractionFolderName(".zip"))
    }

    @Test
    fun theZipTakesTheNameOfItsOneItemOrOfTheFolder() {
        val folder = temp.newFolder("Holidays")
        val file = File(folder, "report.pdf").also { it.writeText("x") }
        val sub = File(folder, "Photos").also { it.mkdir() }
        assertEquals("report.zip", zipName(listOf(file), folder))
        assertEquals("Photos.zip", zipName(listOf(sub), folder))
        assertEquals("Holidays.zip", zipName(listOf(file, sub), folder))
    }
}
