package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SQL on the host (in-memory database, bundled SQLite): the "move" query is the delicate part. */
class FavouriteStoreTest {
    private lateinit var database: AppDatabase
    private var now = 1_000L
    private lateinit var store: FavouriteStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = FavouriteStore(database.favourites()) { now }
    }

    @After
    fun tearDown() = database.close()

    private fun paths() = runBlocking { store.paths.first() }

    @Test
    fun theNewestFavouriteComesFirst() = runBlocking {
        store.add(listOf("/s/a"))
        now += 10
        store.add(listOf("/s/b"))

        assertEquals(listOf("/s/b", "/s/a"), paths())
    }

    @Test
    fun addingTwiceKeepsOneRowAndTheFirstDate() = runBlocking {
        store.add(listOf("/s/a"))
        now += 10
        store.add(listOf("/s/a", "/s/b"))

        assertEquals(listOf("/s/b", "/s/a"), paths())
    }

    @Test
    fun removeDropsOnlyThePathsGiven() = runBlocking {
        store.add(listOf("/s/a", "/s/b"))
        store.remove(listOf("/s/a"))
        store.remove(emptyList())

        assertEquals(listOf("/s/b"), paths())
    }

    @Test
    fun aMovedFileKeepsItsStarAtTheNewPath() = runBlocking {
        store.add(listOf("/s/a.jpg"))
        store.moved("/s/a.jpg", "/s/Trips/a.jpg")

        assertEquals(listOf("/s/Trips/a.jpg"), paths())
    }

    @Test
    fun aMovedFolderTakesTheStarsBelowItAlong() = runBlocking {
        store.add(listOf("/s/Trips", "/s/Trips/a.jpg", "/s/Trips/deep/b.jpg", "/s/Trips2/c.jpg", "/s/TripsX"))
        store.moved("/s/Trips", "/s/Old/Trips")

        assertEquals(
            setOf("/s/Old/Trips", "/s/Old/Trips/a.jpg", "/s/Old/Trips/deep/b.jpg", "/s/Trips2/c.jpg", "/s/TripsX"),
            paths().toSet(),
        )
    }

    @Test
    fun percentAndUnderscoreInNamesAreNotWildcards() = runBlocking {
        store.add(listOf("/s/a_b/x.jpg", "/s/axb/y.jpg", "/s/100%/z.jpg", "/s/1000/w.jpg"))
        store.moved("/s/a_b", "/s/moved")
        store.moved("/s/100%", "/s/pct")

        assertEquals(
            setOf("/s/moved/x.jpg", "/s/axb/y.jpg", "/s/pct/z.jpg", "/s/1000/w.jpg"),
            paths().toSet(),
        )
    }

    @Test
    fun aStarAlreadyAtTheNewPathIsNotDuplicated() = runBlocking {
        store.add(listOf("/s/a.jpg", "/s/b.jpg"))
        store.moved("/s/a.jpg", "/s/b.jpg")

        assertEquals(listOf("/s/b.jpg"), paths())
    }

    @Test
    fun movingSomethingWithoutAStarChangesNothing() = runBlocking {
        store.add(listOf("/s/a.jpg"))
        store.moved("/s/other", "/s/else")

        assertEquals(listOf("/s/a.jpg"), paths())
    }
}
