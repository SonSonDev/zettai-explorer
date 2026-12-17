package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.SectionFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The tags a comic's own file proposes: what is offered, what a tap gives, and which of them are already in use elsewhere. */
@OptIn(ExperimentalCoroutinesApi::class)
class ComicFileTagsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val root = "/storage/emulated/0/Comics"
    private val a = "$root/a.cbz"
    private val b = "$root/b.cbz"
    private val c = "$root/c.cbz"
    private val comics = listOf(IndexedComic(a, 1, 1), IndexedComic(b, 2, 2), IndexedComic(c, 3, 3))
    private val inFiles = mapOf(
        a to listOf("artist:Aoi", "color"),
        b to listOf("artist:Aoi", "language:fr"),
        c to emptyList(),
    )
    private val carried = mapOf(c to listOf("Color"), "/elsewhere/x.cbz" to listOf("language:fr"))
    private val added = mutableListOf<Pair<List<String>, String>>()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(tags: Map<String, List<String>> = carried) = ComicLibraryViewModel(
        index = object : ComicIndex { override suspend fun all() = comics },
        folders = flowOf(SectionFolders()),
        exclusions = flowOf(emptyList()),
        sort = flowOf(ComicSort.Name),
        saveSort = {},
        shortTitles = flowOf(false),
        saveShortTitles = {},
        progress = flowOf(emptyMap()),
        tags = flowOf(tags),
        addTag = { paths, tag -> added += paths.toList() to tag },
        removeTag = { _, _ -> },
        readFileTags = { inFiles[it].orEmpty() },
        io = dispatcher,
        exists = { true },
    ).also { it.refresh() }

    /** Picks the comics and opens the tag panel, which reads their files. */
    private fun pick(vm: ComicLibraryViewModel, vararg paths: String) {
        paths.forEach(vm::toggleSelection)
        vm.loadFileTags()
    }

    private fun content(vm: ComicLibraryViewModel) = vm.state.value as ComicLibraryState.Content

    @Test fun `each picked comic is offered the tags its file writes and it does not carry`() = runTest(dispatcher) {
        val vm = viewModel()
        pick(vm, a, b, c)

        assertEquals(listOf("artist:Aoi", "color"), content(vm).offered[a])
        assertEquals(listOf("artist:Aoi", "language:fr"), content(vm).offered[b])
        // c has nothing proposed, and a comic with nothing to take is left out.
        assertEquals(setOf(a, b), content(vm).offered.keys)
    }

    @Test fun `a tag a comic carries under another spelling is not offered again`() = runTest(dispatcher) {
        val vm = viewModel(mapOf(a to listOf("COLOR")))
        pick(vm, a)

        assertEquals(listOf("artist:Aoi"), content(vm).offered[a])
    }

    @Test fun `taking a tag gives it only to the picked comics whose file proposes it`() = runTest(dispatcher) {
        val vm = viewModel()
        pick(vm, a, b, c)

        vm.takeFileTag("color")

        assertEquals(listOf(listOf(a) to "color"), added)
    }

    @Test fun `a tag proposed by two comics goes to both`() = runTest(dispatcher) {
        val vm = viewModel()
        pick(vm, a, b)

        vm.takeFileTag("artist:Aoi")

        assertEquals(listOf(setOf(a, b)), added.map { it.first.toSet() })
    }

    @Test fun `a tag nobody proposes gives nothing`() = runTest(dispatcher) {
        val vm = viewModel()
        pick(vm, a)

        vm.takeFileTag("language:fr")

        assertEquals(emptyList<Pair<List<String>, String>>(), added)
    }

    @Test fun `the use of a tag counts every comic carrying it ignoring case and accents`() = runTest(dispatcher) {
        val vm = viewModel()
        pick(vm, a)

        assertEquals(1, content(vm).usedBy("color"))
        assertEquals(1, content(vm).usedBy("language:fr"))
        assertEquals(0, content(vm).usedBy("artist:Aoi"))
    }
}
