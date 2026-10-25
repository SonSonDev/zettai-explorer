package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** The file side of the export and import. */
class DataTransferTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var database: AppDatabase
    private lateinit var transfer: DataTransfer
    private val noon = LocalDate.of(2026, 10, 25).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        transfer = DataTransfer(BackupStore(database.backup()) { noon }, Dispatchers.Unconfined) { noon }
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun theExportIsAFileNamedAfterTheDayHoldingTheJson() = runBlocking {
        val file = transfer.writeExport(File(tmp.root, "backup"))

        assertEquals("zettai-data-2026-10-25.json", file.name)
        assertTrue("\"version\": 1" in file.readText())
    }

    @Test
    fun anEarlierExportIsReplacedButOtherFilesAreKept() = runBlocking {
        val dir = File(tmp.root, "backup").apply { mkdirs() }
        val old = File(dir, "zettai-data-2026-01-01.json").apply { writeText("old") }
        val other = File(dir, "notes.txt").apply { writeText("keep") }

        transfer.writeExport(dir)

        assertFalse(old.exists())
        assertTrue(other.exists())
        assertEquals(2, dir.listFiles()!!.size)
    }

    @Test
    fun anExportCanBeImportedBack() = runBlocking {
        database.favourites().add(listOf(com.sonson.zettaiexplorer.data.favourites.FavouriteEntity("/s/a.jpg", 1)))
        val text = transfer.writeExport(File(tmp.root, "backup")).readText()
        database.clearAllTables()

        val result = transfer.import { text }

        assertEquals(ImportResult.Done(1, 0, 0), result)
    }

    @Test
    fun aFileThatCannotBeReadCountsAsInvalid() = runBlocking {
        assertEquals(ImportResult.Invalid, transfer.import { null })
    }
}
