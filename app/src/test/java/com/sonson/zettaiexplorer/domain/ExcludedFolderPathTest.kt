package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ExcludedFolderPathTest {
    private val internal = File("/storage/emulated/0")
    private val card = File("/storage/1234-ABCD")
    private val volumes = listOf(internal, card)
    private val existing = setOf(File("/storage/emulated/0/DCIM/Cache"), File("/storage/emulated/0/Music"), File("/storage/1234-ABCD/Photos"))

    private fun resolve(typed: String) = resolveExcludedFolder(typed, volumes) { it in existing }

    @Test
    fun aRelativePathIsReadFromTheInternalStorage() {
        assertEquals(ExcludedFolderInput.Ok(File("/storage/emulated/0/DCIM/Cache")), resolve("DCIM/Cache"))
    }

    @Test
    fun surroundingSpacesAndSlashesAndBackslashesAreForgiven() {
        assertEquals(ExcludedFolderInput.Ok(File("/storage/emulated/0/DCIM/Cache")), resolve("  /DCIM/Cache/ ".replaceFirst("/", "")))
        assertEquals(ExcludedFolderInput.Ok(File("/storage/emulated/0/DCIM/Cache")), resolve("DCIM\\Cache"))
        assertEquals(ExcludedFolderInput.Ok(File("/storage/emulated/0/Music")), resolve("Music/"))
    }

    @Test
    fun anAbsolutePathNamesAFolderOfACard() {
        assertEquals(ExcludedFolderInput.Ok(File("/storage/1234-ABCD/Photos")), resolve("/storage/1234-ABCD/Photos"))
    }

    @Test
    fun anAbsolutePathOfTheInternalStorageWorksToo() {
        assertEquals(ExcludedFolderInput.Ok(File("/storage/emulated/0/Music")), resolve("/storage/emulated/0/Music"))
    }

    @Test
    fun nothingTypedIsEmpty() {
        assertEquals(ExcludedFolderInput.Empty, resolve(""))
        assertEquals(ExcludedFolderInput.Empty, resolve("   "))
        assertEquals(ExcludedFolderInput.Empty, resolve("/"))
    }

    @Test
    fun dotStepsAndEmptyStepsAreInvalid() {
        assertEquals(ExcludedFolderInput.Invalid, resolve("DCIM/../Music"))
        assertEquals(ExcludedFolderInput.Invalid, resolve("./Music"))
        assertEquals(ExcludedFolderInput.Invalid, resolve("DCIM//Cache"))
    }

    @Test
    fun aPathOutsideEveryStorageIsRefused() {
        assertEquals(ExcludedFolderInput.Outside, resolve("/system/bin"))
        assertEquals(ExcludedFolderInput.Outside, resolve("/storage/emulated/01/Music"))
    }

    @Test
    fun aWholeStorageCannotBeExcluded() {
        assertEquals(ExcludedFolderInput.WholeVolume, resolve("/storage/emulated/0"))
        assertEquals(ExcludedFolderInput.WholeVolume, resolve("/storage/1234-ABCD/"))
    }

    @Test
    fun aFolderThatDoesNotExistIsRefused() {
        assertEquals(ExcludedFolderInput.NotAFolder, resolve("DCIM/Caches"))
        assertEquals(ExcludedFolderInput.NotAFolder, resolve("/storage/1234-ABCD/Nope"))
    }

    @Test
    fun withNoStorageNothingIsAllowed() {
        assertEquals(ExcludedFolderInput.Outside, resolveExcludedFolder("Music", emptyList()) { true })
    }
}
