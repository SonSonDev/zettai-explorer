package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The Gallery's collections travel with the export and the import, like the rest of the organisation data. */
class BackupCollectionsTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var collections: CollectionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        collections = CollectionStore(database.collections())
    }

    @After
    fun tearDown() = database.close()

    private fun summary() = runBlocking { collections.collections.first().associate { it.name to it.folders } }

    @Test
    fun theExportListsEachCollectionWithItsFolders() = runBlocking {
        collections.createOrAdd("Screenshots", listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots"))
        collections.createOrAdd("Empty", emptyList())

        val text = backup.export()

        assertTrue("\"collections\"" in text && "Screenshots" in text && "/s/RetroArch/screenshots" in text && "Empty" in text)
    }

    @Test
    fun anExportComesBackThroughAnImportIntoAnEmptyApp() = runBlocking {
        collections.createOrAdd("Screenshots", listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots"))
        collections.createOrAdd("Empty", emptyList())
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, excluded = 0, collections = 2), result)
        assertEquals(
            mapOf("Empty" to emptyList(), "Screenshots" to listOf("/s/DCIM/Screenshots", "/s/RetroArch/screenshots")),
            summary(),
        )
    }

    @Test
    fun importingTwiceCreatesNothingTheSecondTimeAndMergesFoldersIntoAnExistingName() = runBlocking {
        collections.createOrAdd("Mine", listOf("/s/a"))
        val text = """{"version":1,"exportedAt":1,"collections":[{"name":"mine","folders":["/s/a","/s/b"]},{"name":"New","folders":["/s/c"]}]}"""

        assertEquals(1, (backup.import(text) as ImportResult.Done).collections)
        assertEquals(0, (backup.import(text) as ImportResult.Done).collections)
        assertEquals(mapOf("Mine" to listOf("/s/a", "/s/b"), "New" to listOf("/s/c")), summary())
    }

    @Test
    fun aFileWrittenBeforeTheCollectionsExistedImportsWithNone() = runBlocking {
        val old = """{"version":1,"exportedAt":1,"favourites":[{"path":"/s/a.jpg","addedAt":1}]}"""

        assertEquals(ImportResult.Done(1, 0, 0), backup.import(old))
        assertTrue(summary().isEmpty())
    }

    @Test
    fun aBlankCollectionNameOrFolderRefusesTheWholeFile() = runBlocking {
        val blankName = """{"version":1,"exportedAt":1,"favourites":[{"path":"/ok","addedAt":1}],"collections":[{"name":"  ","folders":[]}]}"""
        val blankFolder = """{"version":1,"exportedAt":1,"collections":[{"name":"C","folders":["/s/a"," "]}]}"""

        assertEquals(ImportResult.Invalid, backup.import(blankName))
        assertEquals(ImportResult.Invalid, backup.import(blankFolder))
        assertTrue(database.favourites().all().isEmpty()) // nothing written, the valid favourite included
        assertTrue(summary().isEmpty())
    }
}
