package com.sonson.zettaiexplorer.data.tags

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.TagChange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the favourites: the move-by-prefix update is the delicate part. */
class TagStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: TagStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = TagStore(database.tags())
    }

    @After
    fun tearDown() = database.close()

    private fun tags() = runBlocking { store.tagsByPath.first() }

    @Test
    fun aPathCarriesSeveralTagsSortedIgnoringCase() = runBlocking {
        store.add(listOf("/s/a"), "voyage")
        store.add(listOf("/s/a"), "Archive")

        assertEquals(mapOf("/s/a" to listOf("Archive", "voyage")), tags())
    }

    @Test
    fun oneTagGoesOnSeveralPathsAtOnce() = runBlocking {
        store.add(listOf("/s/a", "/s/b"), "voyage")

        assertEquals(mapOf("/s/a" to listOf("voyage"), "/s/b" to listOf("voyage")), tags())
    }

    @Test
    fun tagsDifferingByAccentsOrCaseShareTheFirstSpelling() = runBlocking {
        store.add(listOf("/s/a"), "Été")
        store.add(listOf("/s/b"), "ete")

        assertEquals(mapOf("/s/a" to listOf("Été"), "/s/b" to listOf("Été")), tags())
    }

    @Test
    fun addingTheSameTagTwiceChangesNothing() = runBlocking {
        store.add(listOf("/s/a"), "voyage")
        store.add(listOf("/s/a"), "#voyage")

        assertEquals(mapOf("/s/a" to listOf("voyage")), tags())
    }

    @Test
    fun aBlankNameAddsNothing() = runBlocking {
        store.add(listOf("/s/a"), "  # ")

        assertEquals(emptyMap<String, List<String>>(), tags())
    }

    @Test
    fun removeDropsOneTagOnTheGivenPathsOnly() = runBlocking {
        store.add(listOf("/s/a", "/s/b"), "voyage")
        store.add(listOf("/s/a"), "archive")

        store.remove(listOf("/s/a"), "voyage")
        store.remove(emptyList(), "voyage")

        assertEquals(mapOf("/s/a" to listOf("archive"), "/s/b" to listOf("voyage")), tags())
    }

    @Test
    fun aMovedFolderTakesTheTagsBelowItAlong() = runBlocking {
        store.add(listOf("/s/Trips", "/s/Trips/a.jpg", "/s/Trips/deep/b.jpg", "/s/Trips2/c.jpg", "/s/TripsX"), "voyage")

        store.moved("/s/Trips", "/s/Old/Trips")

        assertEquals(
            setOf("/s/Old/Trips", "/s/Old/Trips/a.jpg", "/s/Old/Trips/deep/b.jpg", "/s/Trips2/c.jpg", "/s/TripsX"),
            tags().keys,
        )
    }

    @Test
    fun percentAndUnderscoreInNamesAreNotWildcards() = runBlocking {
        store.add(listOf("/s/a_b/x.jpg", "/s/axb/y.jpg", "/s/100%/z.jpg", "/s/1000/w.jpg"), "t")

        store.moved("/s/a_b", "/s/moved")
        store.moved("/s/100%", "/s/pct")

        assertEquals(setOf("/s/moved/x.jpg", "/s/axb/y.jpg", "/s/pct/z.jpg", "/s/1000/w.jpg"), tags().keys)
    }

    @Test
    fun aMoveOntoATaggedPathKeepsOneRowPerTag() = runBlocking {
        store.add(listOf("/s/a.jpg", "/s/b.jpg"), "voyage")

        store.moved("/s/a.jpg", "/s/b.jpg")

        assertEquals(mapOf("/s/b.jpg" to listOf("voyage")), tags())
    }

    @Test
    fun renamingATagChangesItEverywhere() = runBlocking {
        store.add(listOf("/s/a", "/s/b"), "voyage")
        store.add(listOf("/s/b"), "autre")

        store.rename(listOf(TagChange("voyage", "trip", merges = false)))

        assertEquals(mapOf("/s/a" to listOf("trip"), "/s/b" to listOf("autre", "trip")), tags())
    }

    @Test
    fun renamingToATagInUseMergesWithoutDuplicates() = runBlocking {
        store.add(listOf("/s/a", "/s/b"), "ann")
        store.add(listOf("/s/b", "/s/c"), "ann-lee")

        store.rename(listOf(TagChange("ann", "ann-lee", merges = true)))

        assertEquals(mapOf("/s/a" to listOf("ann-lee"), "/s/b" to listOf("ann-lee"), "/s/c" to listOf("ann-lee")), tags())
    }

    @Test
    fun deletingATagEverywhereKeepsTheOthers() = runBlocking {
        store.add(listOf("/s/a", "/s/b"), "voyage")
        store.add(listOf("/s/a"), "garde")

        store.deleteEverywhere("voyage")

        assertEquals(mapOf("/s/a" to listOf("garde")), tags())
    }
}
