package com.sonson.zettaiexplorer.ui.viewer.comic

import com.sonson.zettaiexplorer.data.comic.ComicProgressLog
import com.sonson.zettaiexplorer.data.settings.ComicMemory
import com.sonson.zettaiexplorer.domain.ComicLandscape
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
    fun `the landscape choice toggles and is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.toggleLandscape()
        assertEquals(ComicLandscape.Strip, memory.comicLandscape.value)
        assertEquals(ComicLandscape.Strip, viewModel.landscape.value)
    }

    @Test
    fun `the scroll toggles and is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.toggleScroll()
        assertEquals(ComicScroll.Vertical, memory.comicScroll.value)
        assertEquals(ComicScroll.Vertical, viewModel.scroll.value)
    }

    @Test
    fun `the direction toggles and is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = viewModel(comic(pages = 2), memory = memory)
        viewModel.toggleDirection()
        assertEquals(ReadingDirection.RightToLeft, memory.comicDirection.value)
        assertEquals(ReadingDirection.RightToLeft, viewModel.direction.value)
    }
}
