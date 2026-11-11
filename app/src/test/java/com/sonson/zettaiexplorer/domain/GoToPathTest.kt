package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class GoToPathTest {
    private val internal = File("/storage/emulated/0")
    private val card = File("/storage/1234-ABCD")
    private val volumes = listOf(internal, card)
    private val everyFolderExists: (File) -> Boolean = { true }

    private fun go(typed: String, base: File = internal, exists: (File) -> Boolean = everyFolderExists) =
        resolveGoToPath(typed, volumes, base, exists)

    @Test
    fun aRelativePathStartsFromTheVolumeBeingBrowsed() {
        assertEquals(GoToInput.Ok(File(internal, "DCIM/Camera")), go("DCIM/Camera"))
        assertEquals(GoToInput.Ok(File(card, "Photos")), go("Photos", base = card))
    }

    @Test
    fun anAbsolutePathCanNameACard() {
        assertEquals(GoToInput.Ok(File(card, "Photos/2024")), go("/storage/1234-ABCD/Photos/2024/"))
    }

    @Test
    fun sdcardStandsForTheInternalStorage() {
        assertEquals(GoToInput.Ok(File(internal, "Download")), go("/sdcard/Download"))
        assertEquals(GoToInput.Ok(internal), go("/sdcard"))
        // Only the exact name: "/sdcard2" is not an alias.
        assertEquals(GoToInput.Outside, go("/sdcard2/x"))
    }

    @Test
    fun aStorageRootIsAllowed() {
        assertEquals(GoToInput.Ok(card), go("/storage/1234-ABCD"))
    }

    @Test
    fun backslashesAndSurroundingSpacesAreTolerated() {
        assertEquals(GoToInput.Ok(File(internal, "DCIM/Camera")), go("  DCIM\\Camera  "))
    }

    @Test
    fun nothingTypedIsEmpty() {
        assertEquals(GoToInput.Empty, go("   "))
        assertEquals(GoToInput.Empty, go("/"))
    }

    @Test
    fun dotStepsAreRefusedNotGuessedAt() {
        assertEquals(GoToInput.Invalid, go("DCIM/../Download"))
        assertEquals(GoToInput.Invalid, go("./DCIM"))
        assertEquals(GoToInput.Invalid, go("a//b"))
    }

    @Test
    fun aPathOutsideEveryStorageIsRefused() {
        assertEquals(GoToInput.Outside, go("/etc"))
        assertEquals(GoToInput.Outside, go("/storage/emulated/00/x"))
    }

    @Test
    fun aMissingFolderOrAFileIsNotAFolder() {
        assertEquals(GoToInput.NotAFolder, go("Nope", exists = { false }))
    }
}
