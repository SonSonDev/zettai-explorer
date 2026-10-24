package com.sonson.zettaiexplorer.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Two sibling folders stand for two volumes: the internal storage and an SD card. */
class VolumeTrashTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var internal: File
    private lateinit var card: File
    private var now = 1_000L
    private lateinit var trash: VolumeTrash

    @Before
    fun setUp() {
        internal = tmp.newFolder("internal")
        card = tmp.newFolder("card")
        trash = VolumeTrash(roots = { listOf(internal, card) }, clock = { now })
    }

    private fun file(dir: File, name: String, text: String = "x") = File(dir, name).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test
    fun anItemIsTrashedOnItsOwnVolume() {
        val onCard = file(card, "Music/song.mp3", "la")
        val onInternal = file(internal, "photo.jpg", "px")

        val items = trash.trash(listOf(onCard, onInternal))

        assertEquals(2, items.size)
        assertFalse(onCard.exists())
        assertFalse(onInternal.exists())
        assertEquals(1, File(card, ".trash").listFiles()!!.size)
        assertEquals(1, File(internal, ".trash").listFiles()!!.size)
    }

    @Test
    fun listingMergesEveryVolumeNewestFirst() {
        val a = file(internal, "a.txt")
        trash.trash(listOf(a))
        now += 10
        val b = file(card, "b.txt")
        trash.trash(listOf(b))

        assertEquals(listOf("b.txt", "a.txt"), trash.list().map { it.name })
    }

    @Test
    fun idsNeverCollideBetweenVolumes() {
        val items = trash.trash(listOf(file(internal, "a.txt"), file(card, "b.txt")))

        assertEquals(2, items.map { it.id }.toSet().size)
    }

    @Test
    fun restoreLooksInTheTrashOfTheOriginalVolume() {
        val onCard = file(card, "Music/song.mp3", "la")
        val items = trash.trash(listOf(onCard))

        val restored = trash.restore(items)

        assertEquals(items, restored)
        assertEquals("la", onCard.readText())
        assertTrue(File(card, ".trash").listFiles()!!.isEmpty())
    }

    @Test
    fun deleteForeverFindsTheItemOnAnyVolume() {
        val items = trash.trash(listOf(file(internal, "a.txt"), file(card, "b.txt")))

        val deleted = trash.deleteForever(items.map { it.id })

        assertEquals(2, deleted)
        assertTrue(trash.list().isEmpty())
    }

    @Test
    fun emptyAndPurgeCoverEveryVolume() {
        trash.trash(listOf(file(internal, "old.txt")))
        now = 5_000
        trash.trash(listOf(file(card, "new.txt")))

        assertEquals(1, trash.purgeOlderThan(2_000)) // only the old one, on the internal storage
        assertEquals(listOf("new.txt"), trash.list().map { it.name })
        assertEquals(1, trash.empty())
        assertTrue(trash.list().isEmpty())
    }

    @Test
    fun aFileOutsideEveryVolumeIsNotTrashed() {
        val outside = tmp.newFile("outside.txt")

        assertTrue(trash.trash(listOf(outside)).isEmpty())
        assertTrue(outside.exists())
    }

    @Test
    fun aVolumeThatIsNotMountedAnymoreIsNotListed() {
        trash.trash(listOf(file(card, "b.txt")))
        val withoutCard = VolumeTrash(roots = { listOf(internal) }, clock = { now })

        assertTrue(withoutCard.list().isEmpty())
        assertEquals(listOf("b.txt"), trash.list().map { it.name }) // back when the card is mounted again
    }
}
