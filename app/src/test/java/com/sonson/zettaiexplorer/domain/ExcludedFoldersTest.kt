package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExcludedFoldersTest {
    private val root = File("storage")

    private fun dir(p: String) = File(root, p)

    private fun paths(vararg p: String) = p.map { dir(it).path }

    @Test
    fun anExclusionBelowTheStartingFolderApplies() {
        val applying = exclusionsFor(listOf(root), paths("DCIM/Cache", "Music"))

        assertEquals(paths("DCIM/Cache", "Music").toSet(), applying)
    }

    @Test
    fun aScanStartedInsideAnExcludedFolderIsNotCutShort() {
        val applying = exclusionsFor(listOf(dir("DCIM/Cache")), paths("DCIM/Cache"))

        assertTrue(applying.isEmpty())
    }

    @Test
    fun aScanStartedBelowAnExcludedFolderIsNotCutShortEither() {
        val applying = exclusionsFor(listOf(dir("DCIM/Cache/Deep")), paths("DCIM/Cache"))

        assertTrue(applying.isEmpty())
    }

    @Test
    fun anExclusionNestedInsideTheOneWeStartedFromStillApplies() {
        val applying = exclusionsFor(listOf(dir("DCIM/Cache")), paths("DCIM/Cache", "DCIM/Cache/Thumbs"))

        assertEquals(paths("DCIM/Cache/Thumbs").toSet(), applying)
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotInside() {
        val applying = exclusionsFor(listOf(dir("DCIM")), paths("DCIM2"))

        assertTrue(applying.isEmpty())
    }

    @Test
    fun severalStartingFoldersEachKeepTheirOwn() {
        val applying = exclusionsFor(listOf(dir("A"), dir("B")), paths("A/x", "B/y", "C/z"))

        assertEquals(paths("A/x", "B/y").toSet(), applying)
    }

    @Test
    fun aFileInsideAnExcludedFolderIsExcluded() {
        val applying = paths("DCIM/Cache").toSet()

        assertTrue(isExcluded(dir("DCIM/Cache/a.jpg"), applying))
        assertTrue(isExcluded(dir("DCIM/Cache"), applying))
        assertTrue(isExcluded(dir("DCIM/Cache/deep/b.jpg"), applying))
    }

    @Test
    fun aFileOutsideIsNotExcludedAndNeitherIsAPrefixLookAlike() {
        val applying = paths("DCIM/Cache").toSet()

        assertFalse(isExcluded(dir("DCIM/a.jpg"), applying))
        assertFalse(isExcluded(dir("DCIM/Cache2/a.jpg"), applying))
        assertFalse(isExcluded(dir("DCIM/Cache/a.jpg"), emptySet()))
    }
}
