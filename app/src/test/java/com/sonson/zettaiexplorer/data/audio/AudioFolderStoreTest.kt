package com.sonson.zettaiexplorer.data.audio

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

/** Real SQL on the host, like the exclusions. */
class AudioFolderStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: AudioFolderStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = AudioFolderStore(database.audioFolders())
    }

    @After
    fun tearDown() = database.close()

    private fun paths() = runBlocking { store.paths.first() }

    @Test
    fun startsEmptyWhichMeansEverything() {
        assertEquals(emptyList<String>(), paths())
    }

    @Test
    fun pathsComeBackSortedAndAddingTwiceKeepsOne() = runBlocking {
        store.add("/s/Music")
        store.add("/s/Audiobooks")
        store.add("/s/Music")

        assertEquals(listOf("/s/Audiobooks", "/s/Music"), paths())
    }

    @Test
    fun removingAFolderLeavesTheOthers() = runBlocking {
        store.add("/s/Music")
        store.add("/s/Podcasts")

        store.remove("/s/Music")

        assertEquals(listOf("/s/Podcasts"), paths())
    }

    @Test
    fun aMovedFolderTakesTheFoldersBelowItAlongButNotItsNeighbours() = runBlocking {
        store.add("/s/Music")
        store.add("/s/Music/Jazz")
        store.add("/s/Music2")

        store.moved("/s/Music", "/s/Songs")

        assertEquals(setOf("/s/Songs", "/s/Songs/Jazz", "/s/Music2"), paths().toSet())
    }
}
