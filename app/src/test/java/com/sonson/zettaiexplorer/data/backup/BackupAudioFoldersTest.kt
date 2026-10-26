package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.audio.AudioFolderStore
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The audio player's folders travel with the export and the import, like the rest of the organisation data. */
class BackupAudioFoldersTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var audio: AudioFolderStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        audio = AudioFolderStore(database.audioFolders())
    }

    @After
    fun tearDown() = database.close()

    private fun paths() = runBlocking { audio.paths.first() }

    @Test
    fun theExportListsTheAudioFolders() = runBlocking {
        audio.add("/s/Music")

        assertTrue("\"audioFolders\"" in backup.export() && "/s/Music" in backup.export())
    }

    @Test
    fun anExportComesBackThroughAnImportIntoAnEmptyApp() = runBlocking {
        audio.add("/s/Music")
        audio.add("/s/Podcasts")
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, audioFolders = 2), result)
        assertEquals(listOf("/s/Music", "/s/Podcasts"), paths())
    }

    @Test
    fun anOlderFileWithoutTheFieldImportsAndChangesNothing() = runBlocking {
        audio.add("/s/Music")

        val result = backup.import("""{"version":1,"exportedAt":1}""")

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0), result)
        assertEquals(listOf("/s/Music"), paths())
    }

    @Test
    fun aBlankAudioFolderMakesTheWholeFileInvalid() = runBlocking {
        val result = backup.import("""{"version":1,"exportedAt":1,"audioFolders":["/s/Music"," "]}""")

        assertEquals(ImportResult.Invalid, result)
        assertEquals(emptyList<String>(), paths())
    }
}
