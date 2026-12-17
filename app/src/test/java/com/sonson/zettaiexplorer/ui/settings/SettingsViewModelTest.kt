package com.sonson.zettaiexplorer.ui.settings

import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.sections.FakeSectionFolderDao
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.settings.InMemoryPreferences
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.HomeSection
import com.sonson.zettaiexplorer.domain.ThemeChoice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The settings page: the appearance choices and the list of excluded folders with its typed-path field. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(volumes: FakeVolumes = FakeVolumes(tmp.root)) = SettingsViewModel(
        store = SettingsStore(InMemoryPreferences()),
        exclusions = ExclusionStore(FakeExcludedFolderDao()),
        sectionFolders = SectionFolderStore(FakeSectionFolderDao()),
        volumes = volumes,
        source = FileSource(Dispatchers.Unconfined),
        operationScope = CoroutineScope(Dispatchers.Unconfined),
        io = Dispatchers.Unconfined,
    )

    private fun folder(path: String) = File(tmp.root, path).apply { mkdirs() }

    private fun type(vm: SettingsViewModel, text: String) {
        vm.typeExcluded(text)
        vm.addExcluded()
    }

    @Test
    fun theAppearanceStartsAtTheDefaultsAndFollowsTheChoices() {
        val vm = viewModel()
        assertEquals(Appearance(), vm.appearance.value)

        vm.setTheme(ThemeChoice.Sober)
        vm.setFont(FontChoice.System)

        assertEquals(Appearance(ThemeChoice.Sober, FontChoice.System), vm.appearance.value)
    }

    @Test
    fun theSectionTabsStayInThePanelUntilPutAtTheBottom() {
        val vm = viewModel()
        assertEquals(false, vm.tabsAtBottom.value)

        vm.setTabsAtBottom(true)

        assertEquals(true, vm.tabsAtBottom.value)
    }

    @Test
    fun noFolderIsExcludedAtFirst() {
        assertEquals(emptyList<String>(), viewModel().excluded.value)
    }

    @Test
    fun anExistingFolderTypedRelativelyIsExcludedAndTheFieldIsCleared() {
        folder("DCIM/Cache")
        val vm = viewModel()

        type(vm, "DCIM/Cache")

        assertEquals(listOf(File(tmp.root, "DCIM/Cache").path), vm.excluded.value)
        assertEquals(ExclusionForm(), vm.form.value)
    }

    @Test
    fun aMistypedFolderIsRefusedWithAReasonAndNothingIsAdded() {
        folder("DCIM")
        val vm = viewModel()

        type(vm, "DCIM/Caches")

        assertEquals(ExclusionProblem.NotAFolder, vm.form.value.problem)
        assertEquals("DCIM/Caches", vm.form.value.typed)
        assertEquals(emptyList<String>(), vm.excluded.value)
    }

    @Test
    fun theReasonDependsOnWhatIsWrong() {
        val vm = viewModel()

        type(vm, "a/../b")
        assertEquals(ExclusionProblem.Invalid, vm.form.value.problem)

        type(vm, "/system/bin")
        assertEquals(ExclusionProblem.Outside, vm.form.value.problem)

        // Android paths start with "/" (a host temp folder does not on Windows), so this one uses an Android-style root.
        val android = viewModel(FakeVolumes(File("/storage/emulated/0")))
        type(android, "/storage/emulated/0")
        assertEquals(ExclusionProblem.WholeVolume, android.form.value.problem)
    }

    @Test
    fun typingAgainClearsTheProblem() {
        val vm = viewModel()
        type(vm, "Nope")

        vm.typeExcluded("Nope2")

        assertNull(vm.form.value.problem)
        assertEquals("Nope2", vm.form.value.typed)
    }

    @Test
    fun excludingTheSameFolderTwiceKeepsOneEntry() {
        folder("Music")
        val vm = viewModel()

        type(vm, "Music")
        type(vm, "Music")

        assertEquals(1, vm.excluded.value?.size)
    }

    @Test
    fun removingAnExclusionBringsTheFolderBack() {
        folder("Music")
        val vm = viewModel()
        type(vm, "Music")

        vm.removeExcluded(File(tmp.root, "Music").path)

        assertEquals(emptyList<String>(), vm.excluded.value)
    }

    @Test
    fun anEmptyFieldDoesNothing() {
        val vm = viewModel()

        type(vm, "  ")

        assertNull(vm.form.value.problem)
        assertEquals(emptyList<String>(), vm.excluded.value)
    }

    // --- the home page's entries ---

    @Test
    fun theHomeStartsWithTheDefaultLayout() {
        assertEquals(HomeLayout.Default, viewModel().homeLayout.value)
    }

    @Test
    fun anEntryIsMovedInsideItsSectionAndTheOrderIsKept() {
        val vm = viewModel()
        vm.moveHomeEntry(HomeEntry.Favourites, 0)

        assertEquals(
            listOf(HomeEntry.Favourites, HomeEntry.Gallery, HomeEntry.Music, HomeEntry.Comics, HomeEntry.Recents, HomeEntry.Tags),
            vm.homeLayout.value!!.entries(HomeSection.Libraries),
        )
    }

    @Test
    fun anEntryCanBeHiddenAndShownAgain() {
        val vm = viewModel()
        vm.showHomeEntry(HomeEntry.Pdf, false)
        assertEquals(setOf(HomeEntry.Pdf), vm.homeLayout.value!!.hidden)

        vm.showHomeEntry(HomeEntry.Pdf, true)
        assertEquals(emptySet<HomeEntry>(), vm.homeLayout.value!!.hidden)
    }

    @Test
    fun theDefaultOrderIsRestoredWithEverythingShown() {
        val vm = viewModel()
        vm.moveHomeEntry(HomeEntry.Apk, 0)
        vm.showHomeEntry(HomeEntry.Trash, false)

        vm.resetHomeLayout()

        assertEquals(HomeLayout.Default, vm.homeLayout.value)
    }
}
