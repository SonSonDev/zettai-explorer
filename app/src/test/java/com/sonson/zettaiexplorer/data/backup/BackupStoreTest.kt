package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Export then import on real SQL (host): the round trip, the merge, and every way a file can be refused. */
class BackupStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var favourites: FavouriteStore
    private lateinit var tags: TagStore
    private lateinit var rules: RuleStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        favourites = FavouriteStore(database.favourites()) { 42L }
        tags = TagStore(database.tags())
        rules = RuleStore(database.sortRules())
    }

    @After
    fun tearDown() = database.close()

    private fun rule(name: String = "Invoices", type: TypeFilter? = TypeFilter.Pdf) =
        SortRule(name = name, query = "#invoice", type = type, scope = "/s/Download", destination = "/s/Documents/Invoices")

    private suspend fun fill() {
        favourites.add(listOf("/s/a.jpg", "/s/Trips"))
        tags.add(listOf("/s/a.jpg"), "voyage")
        tags.add(listOf("/s/a.jpg", "/s/b.jpg"), "archive")
        rules.add(rule())
    }

    private suspend fun snapshot() = Triple(favourites.paths.first().toSet(), tags.tagsByPath.first(), rules.rules.first().map { it.copy(id = 0) })

    @Test
    fun theExportHoldsTheVersionTheDateAndEveryTable() = runBlocking {
        fill()

        val text = backup.export()

        assertTrue("\"version\": 1" in text)
        assertTrue("\"exportedAt\": 1000" in text)
        assertTrue("/s/Trips" in text && "voyage" in text && "#invoice" in text)
    }

    @Test
    fun importingAnExportIntoAnEmptyAppRestoresEverything() = runBlocking {
        fill()
        val before = snapshot()
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 2, tags = 3, rules = 1), result)
        assertEquals(before, snapshot())
    }

    @Test
    fun importingTwiceChangesNothingTheSecondTime() = runBlocking {
        fill()
        val text = backup.export()
        val before = snapshot()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(0, 0, 0), result)
        assertEquals(before, snapshot())
    }

    @Test
    fun theMergeKeepsWhatTheAppAlreadyHasAndAddsTheRest() = runBlocking {
        fill()
        val text = backup.export()
        database.clearAllTables()
        favourites.add(listOf("/s/other.jpg"))
        rules.add(rule("Mine", type = null))

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 2, tags = 3, rules = 1), result)
        assertEquals(setOf("/s/a.jpg", "/s/Trips", "/s/other.jpg"), favourites.paths.first().toSet())
        assertEquals(setOf("Invoices", "Mine"), rules.rules.first().map { it.name }.toSet())
    }

    @Test
    fun anImportedFavouriteKeepsItsOwnDate() = runBlocking {
        val text = """{"version":1,"exportedAt":5,"favourites":[{"path":"/s/a.jpg","addedAt":7}]}"""

        backup.import(text)

        assertEquals(7L, database.favourites().all().single().addedAt)
    }

    @Test
    fun aFileFromANewerAppIsRefusedAndChangesNothing() = runBlocking {
        fill()
        val before = snapshot()

        val result = backup.import("""{"version":2,"exportedAt":1,"favourites":[{"path":"/x","addedAt":1}]}""")

        assertEquals(ImportResult.TooNew, result)
        assertEquals(before, snapshot())
    }

    @Test
    fun textThatIsNotABackupIsRefused() = runBlocking {
        assertEquals(ImportResult.Invalid, backup.import("hello"))
        assertEquals(ImportResult.Invalid, backup.import(""))
        assertEquals(ImportResult.Invalid, backup.import("[]"))
        assertEquals(ImportResult.Invalid, backup.import("""{"version":1}""".dropLast(1))) // cut short
        assertEquals(ImportResult.Invalid, backup.import("""{"exportedAt":1}""")) // no version
    }

    @Test
    fun aFileWithABlankPathOrAnUnknownRuleTypeIsRefusedWhole() = runBlocking {
        fill()
        val before = snapshot()
        val blank = """{"version":1,"exportedAt":1,"favourites":[{"path":"/ok","addedAt":1},{"path":" ","addedAt":1}]}"""
        val unknownType = """{"version":1,"exportedAt":1,"favourites":[{"path":"/ok","addedAt":1}],
            "rules":[{"name":"r","query":"q","type":"Hologram","destination":"/d"}]}"""

        assertEquals(ImportResult.Invalid, backup.import(blank))
        assertEquals(ImportResult.Invalid, backup.import(unknownType))

        assertEquals(before, snapshot()) // the valid favourite "/ok" was not written either
    }

    @Test
    fun unknownKeysOfALaterMinorChangeAreIgnored() = runBlocking {
        val text = """{"version":1,"exportedAt":1,"newThing":true,"favourites":[{"path":"/s/a.jpg","addedAt":1,"star":5}]}"""

        assertEquals(ImportResult.Done(1, 0, 0), backup.import(text))
    }

    @Test
    fun twoIdenticalRulesInOneFileAreAddedOnce() = runBlocking {
        val r = """{"name":"r","query":"q","destination":"/d"}"""

        val result = backup.import("""{"version":1,"exportedAt":1,"rules":[$r,$r]}""")

        assertEquals(ImportResult.Done(0, 0, 1), result)
    }
}
