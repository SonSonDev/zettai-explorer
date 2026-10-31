package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SectionFoldersTest {
    private val roots = listOf(File("/s"))

    @Test
    fun noChoiceAllowsEverythingExceptTheGlobalExclusions() {
        val scope = SectionFolders().scope(FolderSection.Images, listOf("/s/Cache"))
        assertTrue(scope.allows("/s/DCIM/a.jpg"))
        assertFalse(scope.allows("/s/Cache/a.jpg"))
    }

    @Test
    fun theSectionsOwnExclusionsAddToTheGlobalOnes() {
        val folders = SectionFolders(mapOf(FolderSection.Images to FolderChoice(excluded = listOf("/s/Memes"))))
        val scope = folders.scope(FolderSection.Images, listOf("/s/Cache"))
        assertFalse(scope.allows("/s/Memes/a.jpg"))
        assertFalse(scope.allows("/s/Cache/a.jpg"))
        assertTrue(scope.allows("/s/DCIM/a.jpg"))
        // Another section is not affected by them.
        assertTrue(folders.scope(FolderSection.Videos, emptyList()).allows("/s/Memes/a.mp4"))
    }

    @Test
    fun includedFoldersLimitTheSection() {
        val folders = SectionFolders(mapOf(FolderSection.Gallery to FolderChoice(included = listOf("/s/DCIM"))))
        val scope = folders.scope(FolderSection.Gallery, emptyList())
        assertTrue(scope.allows("/s/DCIM/Camera/a.jpg"))
        assertFalse(scope.allows("/s/Pictures/a.jpg"))
        assertFalse(scope.allows("/s/DCIMX/a.jpg")) // whole path steps, not a prefix of text
    }

    @Test
    fun anExclusionBelowAnIncludedFolderApplies() {
        val scope = FolderScope(listOf("/s/DCIM"), listOf("/s/DCIM/Cache"))
        assertTrue(scope.allows("/s/DCIM/Camera/a.jpg"))
        assertFalse(scope.allows("/s/DCIM/Cache/a.jpg"))
    }

    @Test
    fun anExclusionAboveAnIncludedFolderDoesNotEmptyIt() {
        val scope = FolderScope(listOf("/s/DCIM/Camera"), listOf("/s/DCIM"))
        assertTrue(scope.allows("/s/DCIM/Camera/a.jpg"))
    }

    @Test
    fun aWalkStartsAtTheIncludedFoldersOrEverywhere() {
        val (all, allExcluded) = FolderScope(emptyList(), listOf("/s/Cache", "/other")).walk(roots)
        assertEquals(roots, all)
        assertEquals(setOf(File("/s/Cache").path), allExcluded) // only what lies below a starting folder
        val (only, onlyExcluded) = FolderScope(listOf("/s/DCIM"), listOf("/s/DCIM/Cache", "/s/Cache")).walk(roots)
        assertEquals(listOf(File("/s/DCIM")), only)
        assertEquals(setOf(File("/s/DCIM/Cache").path), onlyExcluded)
    }

    @Test
    fun everyTypeFilterAndHomeEntryHasItsSection() {
        assertEquals(FolderSection.Pdf, TypeFilter.Pdf.section())
        assertEquals(FolderSection.Gallery, HomeEntry.Gallery.folderSection())
        assertEquals(FolderSection.Music, HomeEntry.Music.folderSection())
        assertEquals(null, HomeEntry.Favourites.folderSection())
        assertEquals(null, HomeEntry.Trash.folderSection())
        HomeEntry.entries.mapNotNull { it.typeFilter }.forEach { assertEquals(it, it.section().typeFilter) }
    }
}
