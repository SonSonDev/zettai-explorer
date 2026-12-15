package com.sonson.zettaiexplorer.ui.viewer.comic

import com.sonson.zettaiexplorer.data.comic.ComicProgressLog
import com.sonson.zettaiexplorer.data.settings.ComicMemory
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.ComicReading
import com.sonson.zettaiexplorer.domain.comicReading
import com.sonson.zettaiexplorer.domain.ComicProgress
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ReadingDirection
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private class FakeLog(private val saved: MutableMap<String, ComicProgress> = mutableMapOf()) : ComicProgressLog {
    override suspend fun get(path: String): ComicProgress? = saved[path]
    override suspend fun put(path: String, progress: ComicProgress?) {
        if (progress == null) saved.remove(path) else saved[path] = progress
    }
}

private class FakeMemory : ComicMemory {
    override val comicDirection = MutableStateFlow(ReadingDirection.LeftToRight)
    override suspend fun setComicDirection(direction: ReadingDirection) {
        comicDirection.value = direction
    }
    override val comicLandscape = MutableStateFlow(ComicLandscape.SameAsPortrait)
    override suspend fun setComicLandscape(choice: ComicLandscape) {
        comicLandscape.value = choice
    }
    override val comicTurn = MutableStateFlow(ComicTurn.Slide)
    override suspend fun setComicTurn(turn: ComicTurn) {
        comicTurn.value = turn
    }
    override val comicPages = MutableStateFlow(ComicPages.Single)
    override suspend fun setComicPages(pages: ComicPages) {
        comicPages.value = pages
    }
    override val comicFirstAlone = MutableStateFlow(true)
    override suspend fun setComicFirstAlone(alone: Boolean) {
        comicFirstAlone.value = alone
    }
    val lonePages = mutableMapOf<String, Set<Int>>()
    override suspend fun comicLonePages(path: String): Set<Int> = lonePages[path].orEmpty()
    override suspend fun setComicLonePages(path: String, pages: Set<Int>) {
        lonePages[path] = pages
    }
    override val comicFill = MutableStateFlow(com.sonson.zettaiexplorer.domain.ComicFill.White)
    override suspend fun setComicFill(fill: com.sonson.zettaiexplorer.domain.ComicFill) {
        comicFill.value = fill
    }
    val fillings = mutableMapOf<String, com.sonson.zettaiexplorer.domain.ComicFilling>()
    override suspend fun comicFilling(path: String) = fillings[path] ?: com.sonson.zettaiexplorer.domain.ComicFilling()
    override suspend fun setComicFilling(path: String, filling: com.sonson.zettaiexplorer.domain.ComicFilling) {
        fillings[path] = filling
    }
    override val comicScroll = MutableStateFlow(ComicScroll.Paged)
    override suspend fun setComicScroll(scroll: ComicScroll) {
        comicScroll.value = scroll
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ComicViewModelTest {
    @get:Rule val folder = TemporaryFolder()
    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun comic(pages: Int): File {
        val file = folder.newFile("book.cbz")
        ZipOutputStream(file.outputStream()).use { out ->
            repeat(pages) {
                out.putNextEntry(ZipEntry("$it.jpg"))
                out.closeEntry()
            }
        }
        return file
    }

    private fun viewModel(file: File, log: ComicProgressLog = FakeLog(), memory: ComicMemory = FakeMemory()) =
        ComicViewModel(file, memory, log, clock = { 7L }, dispatcher = dispatcher)

    @Test
    fun `opens where it was left and remembers the new page`() = runTest(dispatcher) {
        val file = comic(pages = 5)
        val log = FakeLog(mutableMapOf(file.path to ComicProgress(2, 5, false, 1)))
        val viewModel = viewModel(file, log)
        assertEquals(ComicState.Ready(pageCount = 5, startPage = 2), viewModel.state.value)

        viewModel.onPage(3)
        assertEquals(ComicProgress(3, 5, false, 7), log.get(file.path))
        viewModel.onPage(4)
        assertEquals(ComicProgress(4, 5, true, 7), log.get(file.path))
    }

    @Test
    fun `a remembered page beyond a shortened comic is brought back inside`() = runTest(dispatcher) {
        val file = comic(pages = 3)
        val viewModel = viewModel(file, FakeLog(mutableMapOf(file.path to ComicProgress(40, 50, false, 1))))
        assertEquals(ComicState.Ready(pageCount = 3, startPage = 2), viewModel.state.value)
    }

    @Test
    fun `the landscape choice is set and kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.setLandscape(ComicLandscape.Strip)
        assertEquals(ComicLandscape.Strip, memory.comicLandscape.value)
        assertEquals(ComicLandscape.Strip, viewModel.landscape.value)
    }

    @Test
    fun `top to bottom is the vertical scroll and keeps the direction`() = runTest(dispatcher) {
        val memory = FakeMemory()
        memory.comicDirection.value = ReadingDirection.RightToLeft
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.chooseReading(ComicReading.TopToBottom, ComicLayout.Paged)
        assertEquals(ComicScroll.Vertical, memory.comicScroll.value)
        assertEquals(ReadingDirection.RightToLeft, memory.comicDirection.value)
    }

    @Test
    fun `a sideways direction sets the direction and the paged scroll`() = runTest(dispatcher) {
        val memory = FakeMemory()
        memory.comicScroll.value = ComicScroll.Vertical
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.chooseReading(ComicReading.RightToLeft, ComicLayout.Vertical)
        assertEquals(ReadingDirection.RightToLeft, memory.comicDirection.value)
        assertEquals(ComicScroll.Paged, memory.comicScroll.value)
    }

    @Test
    fun `in the horizontal strip only the direction changes`() = runTest(dispatcher) {
        val memory = FakeMemory()
        memory.comicScroll.value = ComicScroll.Vertical
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.chooseReading(ComicReading.RightToLeft, ComicLayout.Sideways)
        assertEquals(ReadingDirection.RightToLeft, memory.comicDirection.value)
        assertEquals(ComicScroll.Vertical, memory.comicScroll.value)
    }

    @Test
    fun `the panel shows the vertical strip as top to bottom, else the kept direction`() {
        assertEquals(ComicReading.TopToBottom, comicReading(ComicLayout.Vertical, ReadingDirection.RightToLeft))
        assertEquals(ComicReading.RightToLeft, comicReading(ComicLayout.Sideways, ReadingDirection.RightToLeft))
        assertEquals(ComicReading.LeftToRight, comicReading(ComicLayout.Paged, ReadingDirection.LeftToRight))
    }

    @Test
    fun `a page marked alone is kept for this comic and can be taken back`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val file = comic(pages = 6)
        val viewModel = viewModel(file, memory = memory)
        viewModel.setLone(3, true)
        assertEquals(setOf(3), viewModel.lone.value)
        assertEquals(setOf(3), memory.lonePages[file.path])
        viewModel.setLone(3, false)
        assertEquals(emptySet<Int>(), memory.lonePages[file.path])
    }

    @Test
    fun `the marked pages of a comic come back when it is opened again`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val file = comic(pages = 6)
        memory.lonePages[file.path] = setOf(2, 4)
        assertEquals(setOf(2, 4), viewModel(file, memory = memory).lone.value)
    }

    @Test
    fun `the pages choice and the cover choice are kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.setPages(ComicPages.Double)
        viewModel.setFirstAlone(false)
        assertEquals(ComicPages.Double, viewModel.pages.value)
        assertEquals(false, viewModel.firstAlone.value)
    }

    @Test
    fun `the page turn is slide at first and a choice is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        assertEquals(ComicTurn.Slide, viewModel.turn.value)
        viewModel.setTurn(ComicTurn.Curl)
        assertEquals(ComicTurn.Curl, memory.comicTurn.value)
        assertEquals(ComicTurn.Curl, viewModel.turn.value)
    }

    @Test
    fun `the side and the colour of the pages alone are kept per comic and the default apart`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val file = comic(pages = 2)
        val viewModel = viewModel(file, memory = memory)
        viewModel.setSide(com.sonson.zettaiexplorer.domain.ComicSide.Left)
        viewModel.setFill(com.sonson.zettaiexplorer.domain.ComicFill.Black)
        viewModel.setFillDefault(com.sonson.zettaiexplorer.domain.ComicFill.Paper)
        assertEquals(
            com.sonson.zettaiexplorer.domain.ComicFilling(
                com.sonson.zettaiexplorer.domain.ComicSide.Left,
                com.sonson.zettaiexplorer.domain.ComicFill.Black,
            ),
            memory.fillings[file.path],
        )
        assertEquals(com.sonson.zettaiexplorer.domain.ComicFill.Paper, memory.comicFill.value)
        viewModel.setFill(null)
        assertEquals(null, viewModel.filling.value.fill)
        assertEquals(com.sonson.zettaiexplorer.domain.ComicSide.Left, viewModel.filling.value.side)
    }
}
