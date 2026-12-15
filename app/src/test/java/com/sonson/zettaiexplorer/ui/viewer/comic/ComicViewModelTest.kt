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
    val overrideMap = mutableMapOf<String, com.sonson.zettaiexplorer.domain.ComicOverrides>()
    override suspend fun comicOverrides(path: String) = overrideMap[path] ?: com.sonson.zettaiexplorer.domain.ComicOverrides()
    override suspend fun setComicOverrides(path: String, overrides: com.sonson.zettaiexplorer.domain.ComicOverrides) {
        overrideMap[path] = overrides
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
    fun `the landscape choice is this comic's own and the default stays`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val file = comic(pages = 2)
        val viewModel = viewModel(file, memory = memory)
        viewModel.setLandscape(ComicLandscape.Strip)
        assertEquals(ComicLandscape.Strip, viewModel.landscape.value)
        assertEquals(ComicLandscape.SameAsPortrait, memory.comicLandscape.value)
        assertEquals(ComicLandscape.Strip, memory.overrideMap[file.path]?.landscape)
    }

    @Test
    fun `top to bottom is the vertical scroll and keeps the default direction`() = runTest(dispatcher) {
        val memory = FakeMemory()
        memory.comicDirection.value = ReadingDirection.RightToLeft
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.chooseReading(ComicReading.TopToBottom)
        assertEquals(ComicScroll.Vertical, viewModel.scroll.value)
        assertEquals(ReadingDirection.RightToLeft, viewModel.direction.value)
    }

    @Test
    fun `a sideways direction is the paged scroll with that direction, over a vertical default`() = runTest(dispatcher) {
        val memory = FakeMemory()
        memory.comicScroll.value = ComicScroll.Vertical
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        assertEquals(ComicScroll.Vertical, viewModel.scroll.value)
        viewModel.chooseReading(ComicReading.RightToLeft)
        assertEquals(ReadingDirection.RightToLeft, viewModel.direction.value)
        assertEquals(ComicScroll.Paged, viewModel.scroll.value)
        assertEquals(ComicScroll.Vertical, memory.comicScroll.value)
    }

    @Test
    fun `a change of the default shows unless the comic chose its own, and the defaults can be taken back`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.setTurn(ComicTurn.Fade)
        memory.comicTurn.value = ComicTurn.Curl
        memory.comicPages.value = ComicPages.Double
        assertEquals(ComicTurn.Fade, viewModel.turn.value)
        assertEquals(ComicPages.Double, viewModel.pages.value)
        viewModel.useDefaultReading()
        assertEquals(ComicTurn.Curl, viewModel.turn.value)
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
        assertEquals(ComicTurn.Curl, viewModel.turn.value)
    }

    @Test
    fun `the side and the colour of the pages alone are kept per comic and the default apart`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val file = comic(pages = 2)
        val viewModel = viewModel(file, memory = memory)
        viewModel.setSide(com.sonson.zettaiexplorer.domain.ComicSide.Left)
        viewModel.setFill(com.sonson.zettaiexplorer.domain.ComicFill.Black)
        assertEquals(
            com.sonson.zettaiexplorer.domain.ComicOverrides(
                com.sonson.zettaiexplorer.domain.ComicSide.Left,
                com.sonson.zettaiexplorer.domain.ComicFill.Black,
            ),
            memory.overrideMap[file.path],
        )
        viewModel.setFill(null)
        assertEquals(null, viewModel.overrides.value.fill)
        assertEquals(com.sonson.zettaiexplorer.domain.ComicSide.Left, viewModel.overrides.value.side)
    }
}
