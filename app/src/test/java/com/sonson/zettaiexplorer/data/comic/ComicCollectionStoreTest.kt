package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.childrenOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the Gallery's collections. */
class ComicCollectionStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: ComicCollectionStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = ComicCollectionStore(database.comicCollections())
    }

    @After
    fun tearDown() = database.close()

    private fun all() = runBlocking { store.collections.first() }

    private fun named(name: String) = all().first { it.name == name }

    @Test
    fun aCollectionSitsInAnotherAndHoldsItsComics() = runBlocking {
        val gunnm = store.create("GUNNM", null)!!
        val lastOrder = store.create("Last Order", gunnm)!!
        store.add(lastOrder, listOf("/c/lo2.cbz", "/c/lo1.cbz"))

        assertEquals(listOf("GUNNM"), all().childrenOf(null).map { it.name })
        assertEquals(listOf("Last Order"), all().childrenOf(gunnm).map { it.name })
        assertEquals(listOf("/c/lo1.cbz", "/c/lo2.cbz"), named("Last Order").comics)
    }

    @Test
    fun creatingAnExistingSiblingNameGivesTheSameCollection() = runBlocking {
        val first = store.create("GUNNM", null)
        val again = store.create("  gunnm ", null)
        val elsewhere = store.create("GUNNM", first)

        assertEquals(first, again)
        assertNotEquals(first, elsewhere)
        assertNull(store.create("   ", null))
    }

    @Test
    fun aComicIsInOneCollectionAtATimeAndCanLeaveIt() = runBlocking {
        val a = store.create("A", null)!!
        val b = store.create("B", null)!!
        store.add(a, listOf("/c/x.cbz", "/c/y.cbz"))
        store.add(b, listOf("/c/x.cbz"))

        assertEquals(listOf("/c/y.cbz"), named("A").comics)
        assertEquals(listOf("/c/x.cbz"), named("B").comics)

        store.remove(b, listOf("/c/x.cbz"))
        assertEquals(listOf("A"), all().map { it.name })
    }

    @Test
    fun renameRefusesASiblingNameButAllowsItElsewhere() = runBlocking {
        val a = store.create("A", null)!!
        store.create("B", null)
        val inA = store.create("B", a)!!

        assertFalse(store.rename(a, "b"))
        assertTrue(store.rename(inA, "Other"))
        assertTrue(store.rename(a, "A"))
        assertFalse(store.rename(a, " "))
    }

    @Test
    fun aCollectionCannotMoveUnderItselfOrOntoASiblingOfTheSameName() = runBlocking {
        val a = store.create("A", null)!!
        val child = store.create("Child", a)!!
        val grand = store.create("Grand", child)!!
        val b = store.create("B", null)!!
        store.create("A", b)

        assertFalse(store.move(a, child))
        assertFalse(store.move(a, grand))
        assertFalse(store.move(a, a))
        // "A" already exists under B.
        assertFalse(store.move(a, b))
        assertTrue(store.move(child, null))
        assertEquals(listOf("A", "B", "Child"), all().childrenOf(null).map { it.name })
    }

    @Test
    fun deletingACollectionDeletesWhatIsBelowButKeepsOtherCollections() = runBlocking {
        val a = store.create("A", null)!!
        val child = store.create("Child", a)!!
        val other = store.create("Other", null)!!
        store.add(child, listOf("/c/y.cbz"))
        store.add(other, listOf("/c/x.cbz"))

        store.delete(a)

        assertEquals(listOf("Other"), all().map { it.name })
        assertEquals(listOf("/c/x.cbz"), named("Other").comics)
    }

    @Test
    fun aMovedOrRenamedComicIsFollowed() = runBlocking {
        val a = store.create("A", null)!!
        store.add(a, listOf("/c/x.cbz", "/c/dir/y.cbz", "/c/other.cbz"))

        store.moved("/c/x.cbz", "/c/z.cbz")
        store.moved("/c/dir", "/d/dir")

        assertEquals(listOf("/c/other.cbz", "/c/z.cbz", "/d/dir/y.cbz"), named("A").comics)
    }

    @Test
    fun aCollectionLeftWithNoComicInItOrBelowIsDeleted_butAParentOfAFilledOneStays() = runBlocking {
        val parent = store.create("GUNNM", null)!!
        val child = store.create("Last Order", parent)!!
        store.add(child, listOf("/c/a.cbz"))
        assertEquals(listOf("GUNNM", "Last Order"), all().map { it.name })

        store.remove(child, listOf("/c/a.cbz"))

        assertEquals(emptyList<String>(), all().map { it.name })
    }

    @Test
    fun anOrderSetByHandIsKeptAndTheAutomaticOrderComesBack() = runBlocking {
        val a = store.create("A", null)!!
        val b = store.create("B", null)!!
        store.add(a, listOf("/c/1.cbz", "/c/2.cbz", "/c/3.cbz"))
        store.add(b, listOf("/c/4.cbz"))
        assertEquals(listOf("/c/1.cbz", "/c/2.cbz", "/c/3.cbz"), named("A").comics)
        assertFalse(named("A").comicsOrdered)

        store.setComicOrder(a, listOf("/c/3.cbz", "/c/1.cbz", "/c/2.cbz"))
        store.setOrder(listOf(b, a))

        assertEquals(listOf("/c/3.cbz", "/c/1.cbz", "/c/2.cbz"), named("A").comics)
        assertTrue(named("A").comicsOrdered)
        assertEquals(listOf("B", "A"), all().childrenOf(null).map { it.name })

        // A comic added later goes last; a moved file keeps its place.
        store.add(a, listOf("/c/0.cbz"))
        assertEquals("/c/0.cbz", named("A").comics.last())
        store.moved("/c/3.cbz", "/c/9.cbz")
        assertEquals("/c/9.cbz", named("A").comics.first())

        store.clearOrder(null)
        store.clearOrder(a)

        assertEquals(listOf("A", "B"), all().childrenOf(null).map { it.name })
        assertFalse(named("A").comicsOrdered)
        assertEquals(listOf("/c/0.cbz", "/c/1.cbz", "/c/2.cbz", "/c/9.cbz"), named("A").comics)
    }
}
