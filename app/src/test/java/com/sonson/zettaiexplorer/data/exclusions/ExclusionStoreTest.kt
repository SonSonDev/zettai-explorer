package com.sonson.zettaiexplorer.data.exclusions

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the favourites, tags and rules. */
class ExclusionStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: ExclusionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = ExclusionStore(database.excluded())
    }

    @After
    fun tearDown() = database.close()

    private fun paths() = runBlocking { store.paths.first() }

    @Test
    fun pathsComeBackSorted() = runBlocking {
        store.add("/s/Music")
        store.add("/s/DCIM/Cache")

        assertEquals(listOf("/s/DCIM/Cache", "/s/Music"), paths())
    }

    @Test
    fun addingTwiceKeepsOneRow() = runBlocking {
        store.add("/s/Music")
        store.add("/s/Music")

        assertEquals(listOf("/s/Music"), paths())
    }

    @Test
    fun removeDropsOnlyThatPath() = runBlocking {
        store.add("/s/a")
        store.add("/s/b")

        store.remove("/s/a")

        assertEquals(listOf("/s/b"), paths())
    }

    @Test
    fun aRenamedFolderKeepsItsExclusionAndSoDoTheOnesBelowIt() = runBlocking {
        store.add("/s/Photos")
        store.add("/s/Photos/Cache")
        store.add("/s/Photos2")
        store.add("/s/PhotosX/Cache")

        store.moved("/s/Photos", "/s/Pictures")

        assertEquals(setOf("/s/Pictures", "/s/Pictures/Cache", "/s/Photos2", "/s/PhotosX/Cache"), paths().toSet())
    }

    @Test
    fun percentAndUnderscoreInNamesAreNotWildcards() = runBlocking {
        store.add("/s/a_b/c")
        store.add("/s/axb/c")
        store.add("/s/100%/c")
        store.add("/s/1000/c")

        store.moved("/s/a_b", "/s/moved")
        store.moved("/s/100%", "/s/pct")

        assertEquals(setOf("/s/moved/c", "/s/axb/c", "/s/pct/c", "/s/1000/c"), paths().toSet())
    }
}
