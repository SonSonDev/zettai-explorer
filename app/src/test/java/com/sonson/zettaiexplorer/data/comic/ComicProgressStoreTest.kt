package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.backup.BackupStore
import com.sonson.zettaiexplorer.data.backup.ImportResult
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.ComicProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ComicProgressStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: ComicProgressStore
    private val progress = ComicProgress(3, 10, false, 42)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = ComicProgressStore(database.comicProgress())
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `progress is kept, replaced and forgotten`() = runBlocking {
        store.put("/s/a.cbz", progress)
        store.put("/s/a.cbz", progress.copy(page = 5))
        assertEquals(5, store.get("/s/a.cbz")?.page)
        store.put("/s/a.cbz", null)
        assertEquals(emptyMap<String, ComicProgress>(), store.all.first())
    }

    @Test
    fun `progress follows a moved folder`() = runBlocking {
        store.put("/s/Books/a.cbz", progress)
        store.moved("/s/Books", "/s/Read")
        assertEquals(progress, store.get("/s/Read/a.cbz"))
    }

    @Test
    fun `progress travels with the export and the import`() = runBlocking {
        store.put("/s/a.cbz", progress)
        val backup = BackupStore(database.backup()) { 1L }
        val text = backup.export()
        database.clearAllTables()

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, comics = 1), backup.import(text))
        assertEquals(progress, store.get("/s/a.cbz"))
    }
}
