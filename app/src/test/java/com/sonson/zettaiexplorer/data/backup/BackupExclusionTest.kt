package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The excluded folders travel with the export and the import, like the rest of the organisation data. */
class BackupExclusionTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var exclusions: ExclusionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        exclusions = ExclusionStore(database.excluded())
    }

    @After
    fun tearDown() = database.close()

    private fun paths() = runBlocking { exclusions.paths.first() }

    @Test
    fun theExportListsTheExcludedFolders() = runBlocking {
        exclusions.add("/s/DCIM/Cache")
        exclusions.add("/s/Music")

        val text = backup.export()

        assertTrue("\"excluded\"" in text && "/s/DCIM/Cache" in text && "/s/Music" in text)
    }

    @Test
    fun anExportComesBackThroughAnImportIntoAnEmptyApp() = runBlocking {
        exclusions.add("/s/DCIM/Cache")
        exclusions.add("/s/Music")
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, excluded = 2), result)
        assertEquals(listOf("/s/DCIM/Cache", "/s/Music"), paths())
    }

    @Test
    fun importingTwiceAddsNothingTheSecondTimeAndTheMergeKeepsWhatIsThere() = runBlocking {
        exclusions.add("/s/Mine")
        val text = """{"version":1,"exportedAt":1,"excluded":["/s/Music","/s/Mine"]}"""

        assertEquals(ImportResult.Done(0, 0, 0, excluded = 1), backup.import(text))
        assertEquals(ImportResult.Done(0, 0, 0, excluded = 0), backup.import(text))
        assertEquals(listOf("/s/Mine", "/s/Music"), paths())
    }

    @Test
    fun aFileWrittenBeforeTheExclusionsExistedImportsWithNone() = runBlocking {
        val old = """{"version":1,"exportedAt":1,"favourites":[{"path":"/s/a.jpg","addedAt":1}]}"""

        assertEquals(ImportResult.Done(1, 0, 0, excluded = 0), backup.import(old))
    }

    @Test
    fun aBlankExcludedPathRefusesTheWholeFile() = runBlocking {
        val text = """{"version":1,"exportedAt":1,"favourites":[{"path":"/ok","addedAt":1}],"excluded":["/s/a"," "]}"""

        assertEquals(ImportResult.Invalid, backup.import(text))
        assertTrue(database.favourites().all().isEmpty()) // nothing written, the valid favourite included
    }
}
