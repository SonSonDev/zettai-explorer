package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class StorageRootTest {
    private val internal = StorageRoot(File("/storage/emulated/0").path, null, primary = true)
    private val card = StorageRoot(File("/storage/1234-ABCD").path, "SD card", primary = false)
    private val roots = listOf(internal, card)

    @Test
    fun aFileBelongsToTheVolumeThatContainsIt() {
        assertEquals(internal, volumeOf(roots, File("/storage/emulated/0/DCIM/a.jpg")))
        assertEquals(card, volumeOf(roots, File("/storage/1234-ABCD/Music")))
    }

    @Test
    fun aVolumeRootBelongsToItself() {
        assertEquals(card, volumeOf(roots, File(card.path)))
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotInsideTheVolume() {
        assertNull(volumeOf(roots, File("/storage/1234-ABCDE/x")))
        assertNull(volumeOf(roots, File("/storage/emulated/01/x")))
    }

    @Test
    fun theLongestMatchingRootWinsWhenVolumesAreNested() {
        val nested = StorageRoot(File("/storage/emulated/0/Android/media").path, "Nested", primary = false)

        assertEquals(nested, volumeOf(listOf(internal, nested), File("/storage/emulated/0/Android/media/app/x")))
    }

    @Test
    fun aFileOutsideEveryVolumeHasNoVolume() {
        assertNull(volumeOf(roots, File("/somewhere/else")))
        assertNull(volumeOf(emptyList(), File("/storage/emulated/0/a")))
    }
}
