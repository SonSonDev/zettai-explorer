package com.sonson.zettaiexplorer.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrashStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var trashDir: File
    private lateinit var store: TrashStore

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        trashDir = File(root, ".trash")
        store = TrashStore(trashDir)
    }

    private fun file(path: String, text: String = "x") =
        File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test
    fun trashMovesTheFileAndKeepsItsOrigin() {
        val photo = file("a/photo.jpg", "data")
        val items = store.trash(listOf(photo))

        assertEquals(1, items.size)
        assertFalse(photo.exists())
        assertEquals("data", File(trashDir, "${items[0].id}/photo.jpg").readText())
        assertEquals(photo.path, items[0].originalPath)
    }

    @Test
    fun restorePutsTheFileBack() {
        val photo = file("a/photo.jpg", "data")
        val items = store.trash(listOf(photo))

        val restored = store.restore(items)

        assertEquals(items, restored)
        assertEquals("data", photo.readText())
        assertFalse(File(trashDir, items[0].id).exists())
    }

    @Test
    fun restoreNeverOverwritesWhatIsThereNow() {
        val photo = file("a/photo.jpg", "old")
        val items = store.trash(listOf(photo))
        file("a/photo.jpg", "new")

        store.restore(items)

        assertEquals("new", photo.readText())
        assertEquals("old", File(root, "a/photo (1).jpg").readText())
    }

    @Test
    fun restoreRecreatesMissingFolders() {
        val photo = file("deep/er/photo.jpg")
        val items = store.trash(listOf(photo))
        File(root, "deep").deleteRecursively()

        store.restore(items)

        assertTrue(photo.exists())
    }

    @Test
    fun foldersAreTrashedWithTheirContent() {
        file("album/one.txt", "1")
        file("album/sub/two.txt", "2")
        val items = store.trash(listOf(File(root, "album")))

        assertFalse(File(root, "album").exists())
        store.restore(items)
        assertEquals("1", File(root, "album/one.txt").readText())
        assertEquals("2", File(root, "album/sub/two.txt").readText())
    }

    @Test
    fun missingFilesAreIgnored() {
        assertTrue(store.trash(listOf(File(root, "ghost.txt"))).isEmpty())
    }

    // --- listing, deleting for good, retention ---

    private var now = 1_000L
    private fun clockedStore() = TrashStore(trashDir, clock = { now })

    @Test
    fun listShowsNewestFirstWithOriginSizeAndKind() {
        val clocked = clockedStore()
        now = 1_000L
        clocked.trash(listOf(file("a/old.txt", "12345")))
        now = 2_000L
        clocked.trash(listOf(File(root, "a").also { file("a/keep.txt", "1") }))

        val entries = clocked.list()

        assertEquals(listOf("a", "old.txt"), entries.map { it.name })
        assertEquals(2_000L, entries[0].trashedAtMillis)
        assertTrue(entries[0].isDirectory)
        assertEquals(5L, entries[1].sizeBytes)
        assertEquals(File(root, "a/old.txt").path, entries[1].originalPath)
        assertTrue(File(entries[1].storedPath).isFile)
    }

    @Test
    fun listSkipsFoldersWithoutAStoredItem() {
        File(trashDir, "5-0").apply { mkdirs() }.resolve("origin.txt").writeText("/x/y")
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun deleteForeverRemovesOnlyTheGivenItems() {
        val items = store.trash(listOf(file("a.txt"), file("b.txt")))

        assertEquals(1, store.deleteForever(listOf(items[0].id)))

        assertEquals(listOf(items[1].id), store.list().map { it.id })
    }

    @Test
    fun deleteForeverIgnoresIdsThatLeaveTheTrashFolder() {
        val outside = tmp.newFolder("storage", "precious").also { File(it, "f.txt").writeText("keep") }

        assertEquals(0, store.deleteForever(listOf("../precious")))

        assertTrue(File(outside, "f.txt").exists())
    }

    @Test
    fun emptyDeletesEverything() {
        store.trash(listOf(file("a.txt"), file("b.txt")))
        assertEquals(2, store.empty())
        assertTrue(store.list().isEmpty())
    }

    @Test
    fun purgeKeepsRecentItemsAndDeletesExpiredOnes() {
        val clocked = clockedStore()
        now = 1_000L
        clocked.trash(listOf(file("old.txt")))
        now = 9_000L
        clocked.trash(listOf(file("recent.txt")))

        assertEquals(1, clocked.purgeOlderThan(5_000L))

        assertEquals(listOf("recent.txt"), clocked.list().map { it.name })
    }

    @Test
    fun purgeAlsoCleansFoldersLeftByAnInterruptedTrash() {
        val leftover = File(trashDir, "9999999999999-0").apply { mkdirs() }
        File(leftover, "origin.txt").writeText("/x/y")

        assertEquals(1, store.purgeOlderThan(0L)) // not expired by age, but it holds no item

        assertFalse(leftover.exists())
    }

    @Test
    fun twoItemsWithTheSameNameDoNotCollide() {
        val first = file("a/same.txt", "1")
        val second = file("b/same.txt", "2")
        val items = store.trash(listOf(first, second))

        assertEquals(2, items.map { it.id }.toSet().size)
        store.restore(items)
        assertEquals("1", first.readText())
        assertEquals("2", second.readText())
    }
}
