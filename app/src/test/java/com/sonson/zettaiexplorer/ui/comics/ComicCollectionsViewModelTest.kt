package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.data.comic.ComicCollectionStore
import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.data.comic.FakeComicCollectionDao
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.ComicStatus
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.SectionFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ComicCollectionsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val root = "/storage/emulated/0/Comics"
    private val g1 = "$root/Gunnm 01.cbz"
    private val g2 = "$root/Gunnm 02.cbz"
    private val lo1 = "$root/LO 01.cbz"
    private val shot = "$root/One shot.cbz"
    private val comics = listOf(IndexedComic(g1, 1, 1), IndexedComic(g2, 1, 1), IndexedComic(lo1, 1, 1), IndexedComic(shot, 1, 1))
    private lateinit var store: ComicCollectionStore

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        store = ComicCollectionStore(FakeComicCollectionDao())
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ComicLibraryViewModel(
        index = object : ComicIndex { override suspend fun all() = comics },
        folders = flowOf(SectionFolders()),
        exclusions = flowOf(emptyList()),
        sort = flowOf(ComicSort.Name),
        saveSort = {},
        shortTitles = flowOf(false),
        saveShortTitles = {},
        progress = flowOf(emptyMap()),
        tags = flowOf(emptyMap()),
        addTag = { _, _ -> },
        removeTag = { _, _ -> },
        readFileTags = { emptyList() },
        io = dispatcher,
        exists = { true },
        collectionStore = store,
    ).also { it.refresh() }

    private fun content(vm: ComicLibraryViewModel) = vm.state.value as ComicLibraryState.Content

    private fun names(list: List<IndexedComic>) = list.map { it.path.substringAfterLast('/') }

    /** A collection holding [paths], made the way the app does: with comics in it. */
    private suspend fun make(name: String, parent: Long? = null, vararg paths: String): Long {
        val id = store.create(name, parent)!!
        store.add(id, paths.toList())
        return id
    }

    @Test fun `the flat wall is unchanged until the collections are asked for`() = runTest(dispatcher) {
        make("GUNNM", null, g1)
        val vm = viewModel()

        assertEquals(4, content(vm).shownComics.size)
        assertTrue(content(vm).shownCollections.isEmpty())
    }

    @Test fun `the top level of the collections lists only the collections, the loose comics have their own view`() = runTest(dispatcher) {
        make("GUNNM", null, g1, g2)
        val vm = viewModel()
        vm.showCollections()

        assertEquals(listOf("GUNNM"), content(vm).shownCollections.map { it.name })
        assertTrue(content(vm).shownComics.isEmpty())

        vm.showUncollected()

        assertTrue(content(vm).shownCollections.isEmpty())
        assertEquals(listOf("LO 01.cbz", "One shot.cbz"), names(content(vm).shownComics))
    }

    @Test fun `a collection with nothing in it is not shown`() = runTest(dispatcher) {
        make("Empty")
        make("GUNNM", null, g1)
        val vm = viewModel()
        vm.showCollections()

        assertEquals(listOf("GUNNM"), content(vm).shownCollections.map { it.name })
        assertEquals(listOf("GUNNM"), content(vm).collections.map { it.name })
    }

    @Test fun `a collection whose comics are out of sight is not shown, nor listed anywhere`() = runTest(dispatcher) {
        // The vault is locked: its comics are not in the wall at all.
        make("Secret", null, "/vault/hidden 01.cbz")
        make("GUNNM", null, g1)
        val vm = viewModel()
        vm.showCollections()

        assertEquals(listOf("GUNNM"), content(vm).shownCollections.map { it.name })
        assertEquals(listOf("GUNNM"), content(vm).collections.map { it.name })
    }

    @Test fun `a collection is shown through a sub-collection that holds a visible comic`() = runTest(dispatcher) {
        val parent = store.create("GUNNM", null)!!
        make("Last Order", parent, lo1)
        make("Mars Chronicle", parent, "/vault/mc 01.cbz")
        val vm = viewModel()
        vm.showCollections()

        assertEquals(listOf("GUNNM"), content(vm).shownCollections.map { it.name })
        vm.openCollection(parent)
        assertEquals(listOf("Last Order"), content(vm).shownCollections.map { it.name })
        assertEquals(1, content(vm).coverOf(content(vm).collections.first { it.name == "GUNNM" }).second)
    }

    @Test fun `a collection opens onto its own comics and its sub-collections`() = runTest(dispatcher) {
        val gunnm = make("GUNNM", null, g1)
        val lastOrder = make("Last Order", gunnm, lo1)
        val vm = viewModel()
        vm.showCollections()
        vm.openCollection(gunnm)

        assertEquals(listOf("Last Order"), content(vm).shownCollections.map { it.name })
        assertEquals(listOf("Gunnm 01.cbz"), names(content(vm).shownComics))
        vm.openCollection(lastOrder)
        assertEquals(listOf("LO 01.cbz"), names(content(vm).shownComics))
        assertEquals(listOf("GUNNM", "Last Order"), content(vm).trail.map { it.name })
        vm.openParent()
        assertEquals(gunnm, content(vm).openCollection)
        vm.openParent()
        assertNull(content(vm).openCollection)
    }

    @Test fun `a reading state or a tag filter reads the wall flat`() = runTest(dispatcher) {
        make("GUNNM", null, g1)
        val vm = viewModel()
        vm.showCollections()
        assertTrue(content(vm).grouped)

        vm.setStatus(ComicStatus.Unread)

        assertTrue(!content(vm).grouped)
        assertEquals(ComicView.Flat, content(vm).view)
    }

    @Test fun `putting a comic in another collection moves it`() = runTest(dispatcher) {
        val a = make("A", null, g1, lo1)
        val b = make("B", null, g2)
        val vm = viewModel()
        vm.toggleSelection(g1)
        vm.addPickedTo(b)

        assertEquals(listOf(lo1), store.collections.first().first { it.id == a }.comics)
        assertEquals(listOf(g1, g2), store.collections.first().first { it.id == b }.comics.sorted())
    }

    @Test fun `a new collection made from a selection holds those comics, inside the open one when there is one`() = runTest(dispatcher) {
        val gunnm = make("GUNNM", null, g1)
        val vm = viewModel()
        vm.showCollections()
        vm.toggleSelection(shot)
        vm.addPickedToNew("Extras")
        val top = store.collections.first().first { it.name == "Extras" }
        assertNull(top.parentId)
        assertEquals(listOf(shot), top.comics)

        vm.openCollection(gunnm)
        vm.toggleSelection(g1)
        vm.addPickedToNew("Volume 1")
        val inside = store.collections.first().first { it.name == "Volume 1" }
        assertEquals(gunnm, inside.parentId)
        assertEquals(listOf(g1), inside.comics)
    }

    @Test fun `taking a comic out of the open collection leaves it on the wall`() = runTest(dispatcher) {
        val gunnm = make("GUNNM", null, g1, g2)
        val vm = viewModel()
        vm.showCollections()
        vm.openCollection(gunnm)
        vm.toggleSelection(g1)

        vm.removePickedFromOpen()

        assertEquals(listOf("Gunnm 02.cbz"), names(content(vm).shownComics))
        vm.showUncollected()
        assertEquals(3, content(vm).shownComics.size)
    }

    @Test fun `emptying the open collection sends the wall back to the top and it stays there`() = runTest(dispatcher) {
        val gunnm = make("GUNNM", null, g1)
        val other = make("Other", null, g2)
        val vm = viewModel()
        vm.showCollections()
        vm.openCollection(gunnm)
        vm.toggleSelection(g1)

        vm.removePickedFromOpen()

        assertNull(content(vm).openCollection)
        assertEquals(listOf("Other"), content(vm).shownCollections.map { it.name })
        assertEquals(other, content(vm).shownCollections.single().id)
        assertEquals(listOf("Other"), store.collections.first().map { it.name })
    }

    @Test fun `deleting the collection being looked into goes up and keeps the comics`() = runTest(dispatcher) {
        val gunnm = make("GUNNM", null, g1)
        val lastOrder = make("Last Order", gunnm, lo1)
        val vm = viewModel()
        vm.showCollections()
        vm.openCollection(lastOrder)

        vm.deleteCollection(lastOrder)

        assertEquals(gunnm, content(vm).openCollection)
        assertTrue(content(vm).shownCollections.isEmpty())
        assertEquals(4, content(vm).comics.size)
    }

    @Test fun `a taken name is reported once and nothing changes`() = runTest(dispatcher) {
        make("A", null, g1)
        val b = make("B", null, g2)
        val vm = viewModel()

        vm.renameCollection(b, "a")

        assertEquals(ComicLibraryEvent.CollectionNameTaken, vm.events.first())
        assertEquals(listOf("A", "B"), store.collections.first().map { it.name })
    }

    @Test fun `the count of loose comics goes to zero once every comic is in a collection`() = runTest(dispatcher) {
        val all = make("All", null, g1)
        val vm = viewModel()
        assertEquals(3, content(vm).uncollectedCount)

        listOf(g2, lo1, shot).forEach { vm.toggleSelection(it) }
        vm.addPickedTo(all)

        assertEquals(0, content(vm).uncollectedCount)
    }

    @Test fun `an order set by hand rules the collections and the comics of the open one, over hidden ones`() = runTest(dispatcher) {
        val parent = store.create("Series", null)!!
        val a = make("A", parent, g1)
        val b = make("B", parent, g2)
        make("Secret", parent, "/vault/s.cbz")
        val vm = viewModel()
        vm.showCollections()
        vm.openCollection(parent)
        assertEquals(listOf("A", "B"), content(vm).shownCollections.map { it.name })

        vm.nudgeCollection(b, up = true)
        assertEquals(listOf("B", "A"), content(vm).shownCollections.map { it.name })
        assertTrue(content(vm).ordered)

        vm.nudgeCollection(b, up = true) // already first: nothing changes
        assertEquals(listOf("B", "A"), content(vm).shownCollections.map { it.name })

        vm.openCollection(a)
        store.add(a, listOf(lo1, shot))
        assertEquals(listOf("Gunnm 01.cbz", "LO 01.cbz", "One shot.cbz"), names(content(vm).shownComics))
        vm.nudgeComic(shot, up = true)
        assertEquals(listOf("Gunnm 01.cbz", "One shot.cbz", "LO 01.cbz"), names(content(vm).shownComics))
        vm.nudgeComic(shot, up = true)
        assertEquals(listOf("One shot.cbz", "Gunnm 01.cbz", "LO 01.cbz"), names(content(vm).shownComics))

        vm.useAutomaticOrder()
        assertEquals(listOf("Gunnm 01.cbz", "LO 01.cbz", "One shot.cbz"), names(content(vm).shownComics))
        assertEquals(false, content(vm).ordered)
    }
}
