package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.comic.ComicCollectionStore
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.trail
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The comic collections, nested, travel with the export and the import. */
class BackupComicCollectionsTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var store: ComicCollectionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        store = ComicCollectionStore(database.comicCollections())
    }

    @After
    fun tearDown() = database.close()

    /** "GUNNM > Last Order" -> its comics, for every collection. */
    private fun summary() = runBlocking {
        val all = store.collections.first()
        all.associate { c -> all.trail(c.id).joinToString(" > ") { it.name } to c.comics }
    }

    @Test
    fun nestedCollectionsComeBackThroughAnImportIntoAnEmptyApp() = runBlocking {
        val gunnm = store.create("GUNNM", null)!!
        val lastOrder = store.create("Last Order", gunnm)!!
        store.add(lastOrder, listOf("/c/lo1.cbz", "/c/lo2.cbz"))
        store.create("Alone", null)
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(3, (result as ImportResult.Done).comicCollections)
        assertEquals(
            mapOf("Alone" to emptyList(), "GUNNM" to emptyList(), "GUNNM > Last Order" to listOf("/c/lo1.cbz", "/c/lo2.cbz")),
            summary(),
        )
    }

    @Test
    fun importingTwiceAddsNothingTheSecondTime() = runBlocking {
        val gunnm = store.create("GUNNM", null)!!
        store.add(gunnm, listOf("/c/g1.cbz"))
        val text = backup.export()

        val result = backup.import(text)

        assertEquals(0, (result as ImportResult.Done).comicCollections)
        assertEquals(mapOf("GUNNM" to listOf("/c/g1.cbz")), summary())
    }

    @Test
    fun aFileWithABlankCollectionNameIsRefused() = runBlocking {
        val text = """{"version":1,"exportedAt":1,"comicCollections":[{"path":["GUNNM"," "],"comics":[]}]}"""

        assertEquals(ImportResult.Invalid, backup.import(text))
    }

    @Test
    fun anImportLeavesAComicInTheCollectionItIsAlreadyIn() = runBlocking {
        val mine = store.create("Mine", null)!!
        store.add(mine, listOf("/c/x.cbz"))
        val text = """{"version":1,"exportedAt":1,"comicCollections":[{"path":["Theirs"],"comics":["/c/x.cbz","/c/y.cbz"]}]}"""

        backup.import(text)

        assertEquals(mapOf("Mine" to listOf("/c/x.cbz"), "Theirs" to listOf("/c/y.cbz")), summary())
    }

    @Test
    fun anOrderSetByHandTravelsWithTheExport() = runBlocking {
        val b = store.create("B", null)!!
        val a = store.create("A", null)!!
        store.add(a, listOf("/c/1.cbz", "/c/2.cbz"))
        store.add(b, listOf("/c/3.cbz"))
        store.setOrder(listOf(b, a))
        store.setComicOrder(a, listOf("/c/2.cbz", "/c/1.cbz"))
        val text = backup.export()
        database.clearAllTables()

        backup.import(text)

        val all = store.collections.first()
        assertEquals(listOf("B", "A"), all.filter { it.parentId == null }.sortedBy { it.position }.map { it.name })
        assertEquals(listOf("/c/2.cbz", "/c/1.cbz"), all.first { it.name == "A" }.comics)
    }
}
