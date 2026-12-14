package com.sonson.zettaiexplorer.ui.viewer.comic

import com.sonson.zettaiexplorer.data.settings.ComicMemory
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

private class FakeMemory(private val saved: MutableMap<String, Int> = mutableMapOf()) : ComicMemory {
    override val comicDirection = MutableStateFlow(ReadingDirection.LeftToRight)
    override suspend fun setComicDirection(direction: ReadingDirection) {
        comicDirection.value = direction
    }
    override val comicScroll = MutableStateFlow(ComicScroll.Paged)
    override suspend fun setComicScroll(scroll: ComicScroll) {
        comicScroll.value = scroll
    }
    override suspend fun comicPage(path: String): Int? = saved[path]
    override suspend fun setComicPage(path: String, page: Int?) {
        if (page == null) saved.remove(path) else saved[path] = page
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

    @Test
    fun `opens where it was left and remembers the new page`() = runTest(dispatcher) {
        val file = comic(pages = 5)
        val memory = FakeMemory(mutableMapOf(file.path to 2))
        val viewModel = ComicViewModel(file, memory, dispatcher)
        assertEquals(ComicState.Ready(pageCount = 5, startPage = 2), viewModel.state.value)

        viewModel.onPage(3)
        assertEquals(3, memory.comicPage(file.path))
        viewModel.onPage(4)
        assertEquals(null, memory.comicPage(file.path))
    }

    @Test
    fun `a remembered page beyond a shortened comic is brought back inside`() = runTest(dispatcher) {
        val file = comic(pages = 3)
        val viewModel = ComicViewModel(file, FakeMemory(mutableMapOf(file.path to 40)), dispatcher)
        assertEquals(ComicState.Ready(pageCount = 3, startPage = 2), viewModel.state.value)
    }

    @Test
    fun `the scroll toggles and is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = ComicViewModel(comic(pages = 2), memory, dispatcher)
        viewModel.toggleScroll()
        assertEquals(ComicScroll.Vertical, memory.comicScroll.value)
        assertEquals(ComicScroll.Vertical, viewModel.scroll.value)
    }

    @Test
    fun `the direction toggles and is kept`() = runTest(dispatcher) {
        val memory = FakeMemory()
        val viewModel = ComicViewModel(comic(pages = 2), memory, dispatcher)
        viewModel.toggleDirection()
        assertEquals(ReadingDirection.RightToLeft, memory.comicDirection.value)
        assertEquals(ReadingDirection.RightToLeft, viewModel.direction.value)
    }
}
