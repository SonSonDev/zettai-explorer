package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CleanupTest {
    private fun entry(name: String, size: Long, modified: Long) = FileEntry("/s/$name", name, FileType.Other, size, modified)

    @Test
    fun aScreenshotLivesDirectlyInAFolderCalledScreenshots() {
        assertTrue(isScreenshotFile(File("/storage/emulated/0/Pictures/Screenshots/a.png")))
        assertTrue(isScreenshotFile(File("/storage/emulated/0/DCIM/screenshot/a.png")))
        assertTrue(isScreenshotFile(File("/x/SCREENSHOTS/a.png")))
        assertFalse(isScreenshotFile(File("/x/Screenshots/sub/a.png")))
        assertFalse(isScreenshotFile(File("/x/Pictures/Screenshot_2026.png")))
        assertFalse(isScreenshotFile(File("a.png")))
    }

    @Test
    fun largeFilesComeBiggestFirstAndTheOldestFirstForTheOthers() {
        val files = listOf(entry("b", 10, 3), entry("a", 30, 2), entry("c", 20, 1), entry("d", 30, 1))
        assertEquals(listOf("a", "d", "c", "b"), files.sortedForCleanup(CleanupKind.Large).map { it.name })
        assertEquals(listOf("c", "d", "a", "b"), files.sortedForCleanup(CleanupKind.Apk).map { it.name })
        assertEquals(listOf("c", "d", "a", "b"), files.sortedForCleanup(CleanupKind.Screenshots).map { it.name })
    }

    @Test
    fun theSizesAreDecimalMegabytes() {
        assertEquals(100_000_000L, largeFileBytes(DefaultLargeFileMb))
        assertTrue(DefaultLargeFileMb in LargeFileChoicesMb)
    }
}
