package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryCollectionTest {
    private fun entry(path: String) = FileEntry(path, path.substringAfterLast('/'), FileType.Image, 1L, 0L)

    @Test
    fun aNameIsTrimmedCollapsedAndCut() {
        assertEquals("My photos", cleanCollectionName("  My \t photos  "))
        assertEquals(60, cleanCollectionName("x".repeat(100))!!.length)
        assertNull(cleanCollectionName("   "))
    }

    @Test
    fun twoNamesAreTheSameIgnoringCaseAndAccents() {
        assertTrue(sameCollectionName("Été", "ete"))
        assertFalse(sameCollectionName("Été", "ete 2"))
    }

    @Test
    fun aPathIsInAFolderWhenItLiesInItOrBelowByWholeSteps() {
        val folders = listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots/")

        assertTrue(inAnyFolder("/s/DCIM/Screenshots/a.jpg", folders))
        assertTrue(inAnyFolder("/s/DCIM/Screenshots/deep/b.jpg", folders))
        assertTrue(inAnyFolder("/s/RetroArch/screenshots/c.jpg", folders))
        assertFalse(inAnyFolder("/s/DCIM/ScreenshotsOld/d.jpg", folders))
        assertFalse(inAnyFolder("/s/DCIM/e.jpg", folders))
        assertFalse(inAnyFolder("/s/DCIM/e.jpg", emptyList()))
    }

    @Test
    fun theCollectionKeepsTheEntriesOfItsFoldersInOrder() {
        val collection = GalleryCollection(1, "Screenshots", listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots"))
        val entries = listOf(entry("/s/RetroArch/screenshots/a.jpg"), entry("/s/Camera/b.jpg"), entry("/s/DCIM/Screenshots/c.jpg"))

        assertEquals(listOf("/s/RetroArch/screenshots/a.jpg", "/s/DCIM/Screenshots/c.jpg"), collectionEntries(entries, collection).map { it.path })
    }

    @Test
    fun aCollectionWithoutFoldersHoldsNothing() {
        assertTrue(collectionEntries(listOf(entry("/s/a.jpg")), GalleryCollection(1, "Empty", emptyList())).isEmpty())
    }
}
