package com.sonson.zettaiexplorer.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderPickerTest {
    private val internal = File("/storage/emulated/0")
    private val card = File("/storage/1234-ABCD")

    @Test
    fun theStepsRunFromTheStorageRootDownToTheFolder() =
        assertEquals(listOf(internal, File(internal, "DCIM"), File(internal, "DCIM/Cache")), pickerSteps(File(internal, "DCIM/Cache"), listOf(internal, card)))

    @Test
    fun aStorageRootIsItsOwnOnlyStep() = assertEquals(listOf(card), pickerSteps(card, listOf(internal, card)))

    @Test
    fun theStepsStartAtTheRootOfTheStorageThatHoldsTheFolder() =
        assertEquals(listOf(card, File(card, "Photos")), pickerSteps(File(card, "Photos"), listOf(internal, card)))

    @Test
    fun aFolderOutsideEveryStorageKeepsItsWholePath() =
        assertEquals(listOf(File("/"), File("/a"), File("/a/b")), pickerSteps(File("/a/b"), listOf(internal)))
}
