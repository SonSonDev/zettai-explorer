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
    private val comics = listOf(
        IndexedComic("$root/Gunnm 01.cbz", 1, 1), IndexedComic("$root/Gunnm 02.cbz", 1, 1),
        IndexedComic("$root/LO 01.cbz", 1, 1), IndexedComic("$root/One shot.cbz", 1, 1),
    )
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

    @Test fun `the flat wall is unchanged until the collections are asked for`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")

        assertEquals(4, content(vm).shownComics.size)
        assertTrue(content(vm).shownCollections.isEmpty())
    }

    @Test fun `the top level of the collections lists only the collections, the loose comics have their own view`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        val gunnm = store.collections.first().single().id
        vm.toggleSelection("$root/Gunnm 01.cbz")
        vm.toggleSelection("$root/Gunnm 02.cbz")
        vm.addPickedTo(gunnm)
        vm.showCollections()

        assertEquals(listOf("GUNNM"), content(vm).shownCollections.map { it.name })
        assertTrue(content(vm).shownComics.isEmpty())
        assertTrue(content(vm).selection.isEmpty())

        vm.showUncollected()

        assertTrue(content(vm).shownCollections.isEmpty())
        assertEquals(listOf("LO 01.cbz", "One shot.cbz"), names(content(vm).shownComics))
    }

    @Test fun `putting a comic in another collection moves it`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("A")
        vm.createCollection("B")
        val (a, b) = store.collections.first().map { it.id }
        vm.toggleSelection("$root/Gunnm 01.cbz")
        vm.addPickedTo(a)
        vm.toggleSelection("$root/Gunnm 01.cbz")
        vm.addPickedTo(b)

        assertEquals(emptyList<String>(), store.collections.first().first { it.id == a }.comics)
        assertEquals(listOf("$root/Gunnm 01.cbz"), store.collections.first().first { it.id == b }.comics)
    }

    @Test fun `a collection opens onto its own comics and its sub-collections`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        val gunnm = store.collections.first().single().id
        vm.showCollections()
        vm.openCollection(gunnm)
        vm.createCollection("Last Order")
        val lastOrder = store.collections.first().first { it.name == "Last Order" }.id
        vm.toggleSelection("$root/LO 01.cbz")
        vm.addPickedTo(lastOrder)

        assertEquals(listOf("Last Order"), content(vm).shownCollections.map { it.name })
        assertTrue(content(vm).shownComics.isEmpty())
        assertEquals(1, content(vm).coverOf(content(vm).shownCollections.single()).second)
        vm.openCollection(lastOrder)
        assertEquals(listOf("LO 01.cbz"), names(content(vm).shownComics))
        assertEquals(listOf("GUNNM", "Last Order"), content(vm).trail.map { it.name })
        vm.openParent()
        assertEquals(gunnm, content(vm).openCollection)
        vm.openParent()
        assertNull(content(vm).openCollection)
    }

    @Test fun `a reading state or a tag filter reads the wall flat`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        vm.showCollections()
        assertTrue(content(vm).grouped)

        vm.setStatus(ComicStatus.Unread)

        assertTrue(!content(vm).grouped)
        assertEquals(ComicView.Flat, content(vm).view)
    }

    @Test fun `taking a comic out of the open collection leaves it on the wall`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        val gunnm = store.collections.first().single().id
        vm.toggleSelection("$root/Gunnm 01.cbz")
        vm.addPickedTo(gunnm)
        vm.showCollections()
        vm.openCollection(gunnm)
        vm.toggleSelection("$root/Gunnm 01.cbz")

        vm.removePickedFromOpen()

        assertTrue(content(vm).shownComics.isEmpty())
        vm.showUncollected()
        assertEquals(4, content(vm).shownComics.size)
    }

    @Test fun `deleting the collection being looked into goes up and keeps the comics`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        val gunnm = store.collections.first().single().id
        vm.showCollections()
        vm.openCollection(gunnm)
        vm.createCollection("Last Order")
        val lastOrder = store.collections.first().first { it.name == "Last Order" }.id
        vm.openCollection(lastOrder)

        vm.deleteCollection(lastOrder)

        assertEquals(gunnm, content(vm).openCollection)
        assertTrue(content(vm).shownCollections.isEmpty())
        assertEquals(4, content(vm).comics.size)
    }

    @Test fun `a taken name is reported once and nothing changes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("A")
        vm.createCollection("B")
        val b = store.collections.first().first { it.name == "B" }.id

        vm.renameCollection(b, "a")

        assertEquals(com.sonson.zettaiexplorer.ui.comics.ComicLibraryEvent.CollectionNameTaken, vm.events.first())
        assertEquals(listOf("A", "B"), store.collections.first().map { it.name })
    }

    @Test fun `a collection that vanishes while open sends the wall back to the top`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("GUNNM")
        val gunnm = store.collections.first().single().id
        vm.showCollections()
        vm.openCollection(gunnm)
        store.delete(gunnm)

        assertNull(content(vm).openCollection)
    }

    @Test fun `the count of loose comics goes to zero once every comic is in a collection`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.createCollection("All")
        val all = store.collections.first().single().id
        assertEquals(4, content(vm).uncollectedCount)

        comics.forEach { vm.toggleSelection(it.path) }
        vm.addPickedTo(all)

        assertEquals(0, content(vm).uncollectedCount)
    }
}
