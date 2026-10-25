package com.sonson.zettaiexplorer.data.collections

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the favourites, tags and exclusions. */
class CollectionStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: CollectionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = CollectionStore(database.collections())
    }

    @After
    fun tearDown() = database.close()

    private fun all() = runBlocking { store.collections.first() }

    private fun summary() = all().associate { it.name to it.folders }

    @Test
    fun aCollectionHoldsItsFoldersSortedByPath() = runBlocking {
        store.createOrAdd("Screenshots", listOf("/s/RetroArch/screenshots", "/s/DCIM/Screenshots"))

        assertEquals(mapOf("Screenshots" to listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots")), summary())
    }

    @Test
    fun collectionsComeBackSortedByNameIgnoringCase() = runBlocking {
        store.createOrAdd("b", emptyList())
        store.createOrAdd("A", emptyList())

        assertEquals(listOf("A", "b"), all().map { it.name })
    }

    @Test
    fun theNameIsCleanedAndAnEmptyOneMakesNothing() = runBlocking {
        assertNull(store.createOrAdd("   ", listOf("/s/a")))
        store.createOrAdd("  My   photos ", listOf("/s/a"))

        assertEquals(listOf("My photos"), all().map { it.name })
    }

    @Test
    fun theSameNameIgnoringCaseAndAccentsAddsToTheExistingCollection() = runBlocking {
        val first = store.createOrAdd("Été", listOf("/s/a"))
        val second = store.createOrAdd("ete", listOf("/s/b"))

        assertEquals(first, second)
        assertEquals(mapOf("Été" to listOf("/s/a", "/s/b")), summary())
    }

    @Test
    fun addingAFolderTwiceKeepsOneRow() = runBlocking {
        val id = store.createOrAdd("C", listOf("/s/a"))!!
        store.addFolders(id, listOf("/s/a", "/s/a"))

        assertEquals(listOf("/s/a"), all().single().folders)
    }

    @Test
    fun removingAFolderLeavesTheOthers() = runBlocking {
        val id = store.createOrAdd("C", listOf("/s/a", "/s/b"))!!

        store.removeFolder(id, "/s/a")

        assertEquals(listOf("/s/b"), all().single().folders)
    }

    @Test
    fun renamingRefusesAnEmptyNameAndAnotherCollectionsName() = runBlocking {
        val a = store.createOrAdd("A", emptyList())!!
        store.createOrAdd("B", emptyList())

        assertFalse(store.rename(a, "  "))
        assertFalse(store.rename(a, "b"))
        assertTrue(store.rename(a, "a2"))
        assertTrue(store.rename(a, "A2")) // its own name, only the case changes

        assertEquals(listOf("A2", "B"), all().map { it.name })
    }

    @Test
    fun deletingACollectionDeletesItsFoldersAndNothingElse() = runBlocking {
        val a = store.createOrAdd("A", listOf("/s/a"))!!
        store.createOrAdd("B", listOf("/s/a"))

        store.delete(a)

        assertEquals(mapOf("B" to listOf("/s/a")), summary())
        assertEquals(0, database.collections().observeFolders().first().count { it.collectionId == a })
    }

    @Test
    fun aMovedFolderTakesItsSubFoldersAlongButNotAFolderWithTheSamePrefix() = runBlocking {
        store.createOrAdd("C", listOf("/s/DCIM", "/s/DCIM/Sub", "/s/DCIMother"))

        store.moved("/s/DCIM", "/s/Photos")

        assertEquals(listOf("/s/DCIMother", "/s/Photos", "/s/Photos/Sub"), all().single().folders)
    }

    @Test
    fun aMoveOntoAFolderAlreadyInTheCollectionKeepsOneRow() = runBlocking {
        store.createOrAdd("C", listOf("/s/a", "/s/b"))

        store.moved("/s/a", "/s/b")

        assertEquals(listOf("/s/b"), all().single().folders)
    }
}
