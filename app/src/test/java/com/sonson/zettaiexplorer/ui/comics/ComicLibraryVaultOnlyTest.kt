package com.sonson.zettaiexplorer.ui.comics

import com.sonson.zettaiexplorer.data.comic.ComicIndex
import com.sonson.zettaiexplorer.domain.ComicSort
import com.sonson.zettaiexplorer.domain.IndexedComic
import com.sonson.zettaiexplorer.domain.SectionFolders
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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

@OptIn(ExperimentalCoroutinesApi::class)
class ComicLibraryVaultOnlyTest {
    @get:Rule val folder = TemporaryFolder()
    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers_setMain()

    private fun Dispatchers_setMain() = kotlinx.coroutines.Dispatchers.setMain(dispatcher)

    @After fun tearDown() = kotlinx.coroutines.Dispatchers.resetMain()

    private fun viewModel(open: MutableStateFlow<Boolean>, outside: IndexedComic, inVault: List<File>) = ComicLibraryViewModel(
        index = object : ComicIndex { override suspend fun all() = listOf(outside) },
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
        vaultFiles = flowOf(emptyList()),
        vaultOpen = open,
        vaultAll = flowOf(inVault),
    )

    private fun names(vm: ComicLibraryViewModel) = (vm.state.value as ComicLibraryState.Content).comics.map { File(it.path).name.removeSuffix(".cbz") }

    @Test
    fun `vault only lists the comics of the vault and the others come back, and it ends with the vault`() = runTest(dispatcher) {
        val secret = folder.newFile("secret.cbz")
        val open = MutableStateFlow(true)
        val vm = viewModel(open, IndexedComic("/storage/emulated/0/Comics/open.cbz", 1, 1), listOf(secret))
        vm.refresh()

        // Not asked for: the vault's folders in the settings decide, and none is chosen.
        assertEquals(listOf("open"), names(vm))

        vm.setVaultOnly(true)
        assertEquals(listOf("secret"), names(vm))
        assertEquals(true, (vm.state.value as ComicLibraryState.Content).vaultOnly)

        open.value = false
        assertEquals(false, (vm.state.value as ComicLibraryState.Content).vaultOnly)
        open.value = true
        // A new opening of the vault starts again with everything.
        assertEquals(false, (vm.state.value as ComicLibraryState.Content).vaultOnly)
    }
}
