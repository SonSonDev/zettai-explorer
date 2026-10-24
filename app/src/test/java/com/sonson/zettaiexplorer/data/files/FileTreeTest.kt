package com.sonson.zettaiexplorer.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream

/** The cross-volume path of a move: a rename that always fails forces copy, verify, then delete the source. */
class FileTreeTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val alwaysFails: (File, File) -> Boolean = { _, _ -> false }

    private fun file(path: String, text: String = "x") =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test
    fun aSameVolumeMoveIsASingleRename() {
        val source = file("a/one.txt", "data")
        val target = File(tmp.root, "b/one.txt")

        assertEquals(MoveOutcome.Moved, moveTree(source, target))

        assertEquals("data", target.readText())
        assertFalse(source.exists())
    }

    @Test
    fun whenTheRenameFailsAFileIsCopiedVerifiedThenTheSourceIsDeleted() {
        val source = file("a/one.txt", "data")
        source.setLastModified(1_600_000_000_000)
        val target = File(tmp.root, "b/one.txt")

        assertEquals(MoveOutcome.Moved, moveTree(source, target, rename = alwaysFails))

        assertEquals("data", target.readText())
        assertEquals(1_600_000_000_000, target.lastModified())
        assertFalse(source.exists())
        assertTrue(File(tmp.root, "b").list()!!.none { it.endsWith(".part") })
    }

    @Test
    fun aFolderTreeIsMovedWithAllItsContent() {
        file("album/one.txt", "1")
        file("album/sub/two.txt", "22")
        File(tmp.root, "album/empty").mkdirs()

        val outcome = moveTree(File(tmp.root, "album"), File(tmp.root, "out/album"), rename = alwaysFails)

        assertEquals(MoveOutcome.Moved, outcome)
        assertEquals("1", File(tmp.root, "out/album/one.txt").readText())
        assertEquals("22", File(tmp.root, "out/album/sub/two.txt").readText())
        assertTrue(File(tmp.root, "out/album/empty").isDirectory)
        assertFalse(File(tmp.root, "album").exists())
    }

    @Test
    fun aCancelledCopyLeavesTheSourceIntactAndNothingAtTheTarget() {
        val source = file("a/big.bin", "data")
        val target = File(tmp.root, "b/big.bin")

        val outcome = moveTree(source, target, isCancelled = { true }, rename = alwaysFails)

        assertEquals(MoveOutcome.CopyFailed, outcome)
        assertEquals("data", source.readText())
        assertFalse(target.exists())
        assertTrue(File(tmp.root, "b").list()!!.isEmpty())
    }

    @Test
    fun aCancelledFolderCopyRemovesThePartialTree() {
        file("album/one.txt", "1")
        file("album/two.txt", "2")
        val target = File(tmp.root, "out/album")

        val outcome = moveTree(File(tmp.root, "album"), target, isCancelled = { true }, rename = alwaysFails)

        assertEquals(MoveOutcome.CopyFailed, outcome)
        assertFalse(target.exists())
        assertEquals("1", File(tmp.root, "album/one.txt").readText())
        assertEquals("2", File(tmp.root, "album/two.txt").readText())
    }

    @Test
    fun anUnreadableSourceFailsTheCopyAndKeepsTheSource() {
        val source = file("a/secret.txt", "data")
        val target = File(tmp.root, "b/secret.txt")
        source.setReadable(false)
        assumeFalse("this file system ignores read permission", source.canRead())

        val outcome = moveTree(source, target, rename = alwaysFails)

        source.setReadable(true)
        assertEquals(MoveOutcome.CopyFailed, outcome)
        assertTrue(source.exists())
        assertFalse(target.exists())
    }

    @Test
    fun ifTheSourceCannotBeDeletedTheCopyStaysAndTheOutcomeSaysSo() {
        val source = file("a/one.txt", "data")
        val target = File(tmp.root, "b/one.txt")

        // An open handle blocks deleting the file on Windows; Linux unlinks it anyway, and the test is skipped there.
        FileInputStream(source).use {
            val outcome = moveTree(source, target, rename = alwaysFails)

            assumeTrue("this file system lets an open file be deleted", source.exists())
            assertEquals(MoveOutcome.CopiedButSourceKept, outcome)
            assertEquals("data", target.readText())
        }
    }

    @Test
    fun treeStatsCountBytesAndFilesRecursively() {
        file("a/one.txt", "12345")
        file("a/sub/two.txt", "123")
        File(tmp.root, "a/empty").mkdirs()

        assertEquals(TreeStats(bytes = 8, files = 2), File(tmp.root, "a").treeStats())
        assertEquals(TreeStats(bytes = 5, files = 1), File(tmp.root, "a/one.txt").treeStats())
    }
}
