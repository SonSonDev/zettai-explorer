package com.sonson.zettaiexplorer.data.rules

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the favourites and tags. */
class RuleStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: RuleStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = RuleStore(database.sortRules())
    }

    @After
    fun tearDown() = database.close()

    private fun rule(name: String, type: TypeFilter? = null, scope: String? = "/s/Download") =
        SortRule(name = name, query = "#invoice", type = type, scope = scope, destination = "/s/Documents/Invoices")

    @Test
    fun aSavedRuleComesBackWithAllItsFields() = runBlocking {
        store.add(rule("Invoices", TypeFilter.Pdf))

        val saved = store.rules.first().single()

        assertEquals("Invoices", saved.name)
        assertEquals("#invoice", saved.query)
        assertEquals(TypeFilter.Pdf, saved.type)
        assertEquals("/s/Download", saved.scope)
        assertEquals("/s/Documents/Invoices", saved.destination)
        assertEquals(true, saved.id > 0)
    }

    @Test
    fun aRuleWithoutTypeOrFolderKeepsThemNull() = runBlocking {
        store.add(rule("Everything", type = null, scope = null))

        val saved = store.rules.first().single()

        assertEquals(null, saved.type)
        assertEquals(null, saved.scope)
    }

    @Test
    fun rulesAreListedByNameIgnoringCase() = runBlocking {
        store.add(rule("beta"))
        store.add(rule("Alpha"))
        store.add(rule("Gamma"))

        assertEquals(listOf("Alpha", "beta", "Gamma"), store.rules.first().map { it.name })
    }

    @Test
    fun deleteRemovesOnlyThatRule() = runBlocking {
        store.add(rule("a"))
        store.add(rule("b"))
        val a = store.rules.first().first { it.name == "a" }

        store.delete(a.id)

        assertEquals(listOf("b"), store.rules.first().map { it.name })
    }
}
