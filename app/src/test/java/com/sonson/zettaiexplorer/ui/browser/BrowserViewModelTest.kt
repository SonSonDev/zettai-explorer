package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.ClipboardMode
import com.sonson.zettaiexplorer.data.files.ConflictChoice
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.InProcessPasteRunner
import com.sonson.zettaiexplorer.data.files.OperationTracker
import com.sonson.zettaiexplorer.data.files.PasteExecutor
import com.sonson.zettaiexplorer.data.files.PasteJobStore
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.exclusions.FakeExcludedFolderDao
import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FakeVolumes
import com.sonson.zettaiexplorer.data.rules.FakeSortRuleDao
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.home.HomeCountSource
import com.sonson.zettaiexplorer.domain.HomeCounts
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.NameProblem
import com.sonson.zettaiexplorer.domain.SortKey
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    // Outside tmp.root, which is the browsed storage root.
    private val jobsDir by lazy { java.nio.file.Files.createTempDirectory("jobs").toFile() }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        volumes: FakeVolumes = FakeVolumes(tmp.root),
        counter: (suspend () -> HomeCounts)? = null,
        layout: Flow<HomeLayout> = flowOf(HomeLayout.Default),
        viewPrefs: BrowseViewPrefs = BrowseViewPrefs.None,
        recents: Flow<List<String>> = flowOf(emptyList()),
    ): BrowserViewModel {
        val trash = VolumeTrash({ volumes.roots.map { it.dir } })
        val operations = FileOperations(Dispatchers.Unconfined, trash)
        val tracker = OperationTracker()
        val store = PasteJobStore(File(jobsDir, "jobs"))
        return BrowserViewModel(
            source = FileSource(Dispatchers.Unconfined),
            operations = operations,
            operationScope = CoroutineScope(Dispatchers.Unconfined),
            startRoot = tmp.root,
            runner = InProcessPasteRunner(PasteExecutor(operations, store, tracker), store, tracker),
            tracker = tracker,
            volumes = volumes,
            favourites = FavouriteStore(FakeFavouriteDao()),
            tags = TagStore(FakeItemTagDao()),
            rules = RuleStore(FakeSortRuleDao()),
            exclusions = ExclusionStore(FakeExcludedFolderDao()),
            io = Dispatchers.Unconfined,
            homeLayout = layout,
            homeCounter = counter?.let { count -> HomeCountSource { count() } },
            viewPrefs = viewPrefs,
            recents = recents,
        )
    }

    private fun names(vm: BrowserViewModel) =
        (vm.state.value.listing as Listing.Content).entries.map { it.name }

    private fun file(path: String, text: String = "x") =
        File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    // --- listing and navigation ---

    @Test
    fun emptyFolderShowsEmptyState() {
        assertEquals(Listing.Empty, viewModel().state.value.listing)
    }

    @Test
    fun openingAFolderThenUpReturnsToRoot() {
        file("sub/inner.txt")
        val vm = viewModel()

        vm.open(File(tmp.root, "sub"))
        assertFalse(vm.state.value.atRoot)
        assertEquals(listOf("inner.txt"), names(vm))

        assertTrue(vm.up())
        assertTrue(vm.state.value.atRoot)
        assertEquals(listOf("sub"), names(vm))
    }

    @Test
    fun upAtRootDoesNothing() {
        assertFalse(viewModel().up())
    }

    @Test
    fun theSavedSortAndViewAreAppliedAtStartAndNewChoicesAreSaved() {
        file("b.txt", "bb")
        file("a.txt", "a")
        val savedSorts = mutableListOf<SortOrder>()
        val savedGrid = mutableListOf<Boolean>()
        val prefs = BrowseViewPrefs(
            sort = flowOf(SortOrder(SortKey.Size, descending = true)),
            grid = flowOf(true),
            saveSort = { savedSorts += it },
            saveGrid = { savedGrid += it },
        )

        val vm = viewModel(viewPrefs = prefs)

        assertEquals(SortOrder(SortKey.Size, descending = true), vm.state.value.sort)
        assertEquals(ViewMode.Grid, vm.state.value.viewMode)
        assertEquals(listOf("b.txt", "a.txt"), names(vm))

        vm.toggleViewMode()
        vm.setSort(SortOrder(SortKey.Name))
        assertEquals(listOf(false), savedGrid)
        assertEquals(listOf(SortOrder(SortKey.Name)), savedSorts)
    }

    @Test
    fun selectedPathsComeInTheOrderOfTheList() {
        val a = file("a.txt")
        val b = file("b.txt")
        val vm = viewModel()
        vm.open(tmp.root)

        vm.toggleSelection(b.path)
        vm.toggleSelection(a.path)

        assertEquals(listOf(a.path, b.path), vm.state.value.selectedPathsInListOrder)
    }

    @Test
    fun changingSortReordersTheListing() {
        file("a", "1")
        file("b", "12345")
        val vm = viewModel()
        assertEquals(listOf("a", "b"), names(vm))

        vm.setSort(SortOrder(SortKey.Size, descending = true))
        assertEquals(listOf("b", "a"), names(vm))
    }

    @Test
    fun hiddenToggleRevealsDotFiles() {
        file(".hidden")
        val vm = viewModel()
        assertEquals(Listing.Empty, vm.state.value.listing)

        vm.toggleHidden()
        assertEquals(listOf(".hidden"), names(vm))
    }

    @Test
    fun viewModeTogglesBetweenListAndGridAndSurvivesNavigation() {
        file("sub/a.txt")
        val vm = viewModel()
        assertEquals(ViewMode.List, vm.state.value.viewMode)

        vm.toggleViewMode()
        vm.open(File(tmp.root, "sub"))
        assertEquals(ViewMode.Grid, vm.state.value.viewMode)

        vm.toggleViewMode()
        assertEquals(ViewMode.List, vm.state.value.viewMode)
    }

    @Test
    fun theStateKnowsTheRootForThePathBar() {
        assertEquals(tmp.root, viewModel().state.value.root)
    }

    // --- selection ---

    @Test
    fun toggleSelectionEntersAndLeavesSelectionMode() {
        val photo = file("a.txt")
        val vm = viewModel()

        vm.toggleSelection(photo.path)
        assertTrue(vm.state.value.selecting)
        vm.toggleSelection(photo.path)
        assertFalse(vm.state.value.selecting)
    }

    @Test
    fun backLeavesSelectionModeBeforeLeavingTheFolder() {
        file("sub/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "sub"))
        vm.toggleSelection(File(tmp.root, "sub/a.txt").path)

        assertTrue(vm.up())
        assertFalse(vm.state.value.selecting)
        assertFalse(vm.state.value.atRoot) // still in "sub"
    }

    @Test
    fun selectAllSelectsEveryEntry() {
        file("a"); file("b"); file("c")
        val vm = viewModel()

        vm.selectAll()

        assertEquals(3, vm.state.value.selection.size)
    }

    // --- folder tree (tablet) ---

    private fun treeNames(vm: BrowserViewModel, path: File) = vm.state.value.treeChildren[path.path]?.map { it.name }

    @Test
    fun theTreeStartsWithTheRootOpenAndItsFoldersListed() {
        File(tmp.root, "DCIM").mkdirs()
        File(tmp.root, "Music").mkdirs()
        file("note.txt") // files are not tree nodes
        val vm = viewModel()

        assertEquals(setOf(tmp.root.path), vm.state.value.treeExpanded)
        assertEquals(listOf("DCIM", "Music"), treeNames(vm, tmp.root))
    }

    @Test
    fun theTreeSortsFoldersByNameIgnoringCase() {
        File(tmp.root, "beta").mkdirs()
        File(tmp.root, "Alpha").mkdirs()
        File(tmp.root, "charlie").mkdirs()

        assertEquals(listOf("Alpha", "beta", "charlie"), treeNames(viewModel(), tmp.root))
    }

    @Test
    fun togglingAFolderOpensItAndListsItsSubFolders() {
        File(tmp.root, "DCIM/Camera").mkdirs()
        val vm = viewModel()
        val dcim = File(tmp.root, "DCIM")

        vm.toggleTreeNode(dcim.path)

        assertTrue(dcim.path in vm.state.value.treeExpanded)
        assertEquals(listOf("Camera"), treeNames(vm, dcim))

        vm.toggleTreeNode(dcim.path)
        assertFalse(dcim.path in vm.state.value.treeExpanded)
    }

    @Test
    fun togglingTheTreeDoesNotLeaveTheFolderBeingBrowsed() {
        File(tmp.root, "DCIM").mkdirs()
        val vm = viewModel()

        vm.toggleTreeNode(File(tmp.root, "DCIM").path)

        assertEquals(tmp.root, vm.state.value.dir)
    }

    @Test
    fun openingADeepFolderOpensEveryStepOfTheTree() {
        File(tmp.root, "a/b/c").mkdirs()
        val vm = viewModel()

        vm.open(File(tmp.root, "a/b"))

        val expanded = vm.state.value.treeExpanded
        assertTrue(File(tmp.root, "a").path in expanded)
        assertTrue(File(tmp.root, "a/b").path in expanded)
        assertEquals(listOf("c"), treeNames(vm, File(tmp.root, "a/b")))
    }

    @Test
    fun theTreeHidesDotFoldersUntilHiddenFilesAreShown() {
        File(tmp.root, ".cache").mkdirs()
        File(tmp.root, "visible").mkdirs()
        val vm = viewModel()
        assertEquals(listOf("visible"), treeNames(vm, tmp.root))

        vm.toggleHidden()

        assertEquals(listOf(".cache", "visible"), treeNames(vm, tmp.root))
    }

    @Test
    fun theTreeSeesAFolderCreatedByAFileOperation() = runTest {
        val vm = viewModel()
        assertEquals(emptyList<String>(), treeNames(vm, tmp.root))
        file("album/one.txt")

        vm.refresh()

        assertEquals(listOf("album"), treeNames(vm, tmp.root))
    }

    // --- several volumes ---

    // A second volume must live outside tmp.root (the internal storage), so it gets its own temp folder.
    private val card by lazy { java.nio.file.Files.createTempDirectory("card").toFile() }

    private fun twoVolumes() = FakeVolumes(
        listOf(StorageRoot(tmp.root.path, null, primary = true), StorageRoot(card.path, "SD card", primary = false)),
    )

    private fun cardFile(path: String, text: String = "x") = File(card, path).apply { parentFile!!.mkdirs(); writeText(text) }

    @Test
    fun everyMountedVolumeIsKnownToTheState() {
        val vm = viewModel(twoVolumes())

        assertEquals(listOf(tmp.root.path, card.path), vm.state.value.roots.map { it.path })
        assertEquals(tmp.root, vm.state.value.root)
    }

    @Test
    fun openingAFolderOfAnotherVolumeMakesThatVolumeTheRoot() {
        cardFile("Music/song.mp3")
        val vm = viewModel(twoVolumes())

        vm.open(card)
        assertEquals(card, vm.state.value.root)
        assertTrue(vm.state.value.atRoot)
        assertEquals("SD card", vm.state.value.rootLabel)

        vm.open(File(card, "Music"))
        assertEquals(card, vm.state.value.root)
        assertFalse(vm.state.value.atRoot)
        assertEquals(listOf("song.mp3"), names(vm))
    }

    @Test
    fun backStopsAtTheRootOfTheCurrentVolume() {
        cardFile("Music/song.mp3")
        val vm = viewModel(twoVolumes())
        vm.open(File(card, "Music"))

        assertTrue(vm.up())
        assertEquals(card, vm.state.value.dir)
        assertTrue(vm.up()) // does not climb out of the card into the internal storage: it goes to the home page
        assertEquals(card, vm.state.value.dir)
        assertTrue(vm.state.value.home)
        assertFalse(vm.up())
    }

    @Test
    fun unpluggingTheVolumeBeingBrowsedFallsBackToTheInternalStorage() {
        cardFile("Music/song.mp3")
        val volumes = twoVolumes()
        val vm = viewModel(volumes)
        vm.open(File(card, "Music"))

        volumes.roots = volumes.roots.take(1)
        vm.refreshVolumes()

        assertEquals(tmp.root, vm.state.value.root)
        assertEquals(tmp.root, vm.state.value.dir)
        assertEquals(listOf(tmp.root.path), vm.state.value.roots.map { it.path })
    }

    @Test
    fun pluggingAVolumeAddsItWithoutLeavingTheCurrentFolder() {
        File(tmp.root, "sub").mkdirs()
        val volumes = FakeVolumes(tmp.root)
        val vm = viewModel(volumes)
        vm.open(File(tmp.root, "sub"))

        volumes.roots = twoVolumes().roots
        vm.refreshVolumes()

        assertEquals(2, vm.state.value.roots.size)
        assertEquals(File(tmp.root, "sub"), vm.state.value.dir)
    }

    @Test
    fun aTypeScanCoversEveryVolume() {
        file("internal.jpg")
        cardFile("DCIM/card.jpg")
        val vm = viewModel(twoVolumes())

        vm.openType(TypeFilter.Images)

        assertEquals(listOf("card.jpg", "internal.jpg"), names(vm).sorted())
    }

    @Test
    fun theTreeListsAVolumeWhenItsNodeIsOpened() {
        cardFile("Music/song.mp3")
        val vm = viewModel(twoVolumes())

        vm.toggleTreeNode(card.path)

        assertEquals(listOf("Music"), treeNames(vm, card))
    }

    @Test
    fun deletingOnAnotherVolumeTrashesItThereAndNotOnTheInternalStorage() = runTest {
        val song = cardFile("Music/song.mp3", "la")
        val vm = viewModel(twoVolumes())
        vm.open(File(card, "Music"))

        vm.toggleSelection(song.path)
        vm.requestDelete()
        vm.deleteSelection()

        assertFalse(song.exists())
        assertTrue(File(card, ".trash").listFiles()!!.isNotEmpty())
        assertFalse(File(tmp.root, ".trash").exists())
    }

    // --- type shortcuts ---

    @Test
    fun aTypeShortcutListsMatchingFilesFromEveryFolder() {
        file("a.jpg")
        file("DCIM/Camera/b.png")
        file("notes.txt")
        val vm = viewModel()

        vm.openType(TypeFilter.Images)

        assertTrue(vm.state.value.inTypeView)
        assertFalse(vm.state.value.scanning)
        assertEquals(listOf("a.jpg", "b.png"), names(vm))
    }

    @Test
    fun aTypeShortcutWithNoMatchShowsTheEmptyState() {
        file("notes.txt")
        val vm = viewModel()

        vm.openType(TypeFilter.Pdf)

        assertEquals(Listing.Empty, vm.state.value.listing)
    }

    @Test
    fun backLeavesTheTypeViewForTheFolderView() {
        file("a.jpg")
        file("sub/b.txt")
        val vm = viewModel()
        vm.open(tmp.root) // in a folder, not on the home page
        vm.openType(TypeFilter.Images)

        assertTrue(vm.up())

        assertFalse(vm.state.value.inTypeView)
        assertFalse(vm.state.value.home)
        assertEquals(listOf("sub", "a.jpg"), names(vm))
        assertTrue(vm.up()) // the root of the storage: Back goes to the home page
        assertTrue(vm.state.value.home)
        assertFalse(vm.up()) // nothing left to do
    }

    @Test
    fun openingAFolderLeavesTheTypeView() {
        file("sub/b.txt")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)

        vm.open(File(tmp.root, "sub"))

        assertFalse(vm.state.value.inTypeView)
        assertEquals(listOf("b.txt"), names(vm))
    }

    @Test
    fun nothingCanBePastedIntoATypeView() {
        file("src/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)
        vm.copy()
        assertTrue(vm.canPaste())

        vm.openType(TypeFilter.Images)

        assertFalse(vm.canPaste())
    }

    @Test
    fun deletingFromATypeViewRemovesTheFileFromTheResults() = runTest {
        val photo = file("deep/a.jpg")
        file("deep/b.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)

        vm.toggleSelection(photo.path)
        vm.requestDelete()
        vm.deleteSelection()

        assertEquals(listOf("b.jpg"), names(vm))
        assertTrue(vm.state.value.inTypeView)
    }

    @Test
    fun backLeavesSelectionBeforeTheTypeView() {
        file("a.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        vm.toggleSelection(File(tmp.root, "a.jpg").path)

        vm.up()
        assertTrue(vm.state.value.inTypeView)
        assertFalse(vm.state.value.selecting)

        vm.up()
        assertFalse(vm.state.value.inTypeView)
    }

    @Test
    fun hiddenToggleRescansTheTypeView() {
        file(".hidden.jpg")
        file("visible.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        assertEquals(listOf("visible.jpg"), names(vm))

        vm.toggleHidden()

        assertEquals(listOf(".hidden.jpg", "visible.jpg"), names(vm).sorted())
    }

    // --- clipboard, paste ---

    @Test
    fun cutThenPasteMovesTheFileAndEmptiesTheClipboard() = runTest {
        file("src/a.txt", "data")
        File(tmp.root, "dst").mkdirs()
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)

        vm.cut()
        assertFalse(vm.state.value.selecting)
        assertEquals(ClipboardMode.Cut, vm.state.value.clipboard?.mode)

        vm.open(File(tmp.root, "dst"))
        assertTrue(vm.canPaste())
        vm.paste()
        vm.events.first()

        assertEquals("data", File(tmp.root, "dst/a.txt").readText())
        assertFalse(File(tmp.root, "src/a.txt").exists())
        assertNull(vm.state.value.clipboard)
    }

    @Test
    fun copyKeepsTheClipboardForAnotherPaste() = runTest {
        file("src/a.txt")
        File(tmp.root, "dst").mkdirs()
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)
        vm.copy()
        vm.open(File(tmp.root, "dst"))

        vm.paste()
        vm.events.first()

        assertNotNull(vm.state.value.clipboard)
        assertTrue(File(tmp.root, "src/a.txt").exists())
    }

    @Test
    fun movingIntoTheSameFolderCannotBePasted() {
        file("src/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)
        vm.cut()

        assertFalse(vm.canPaste())
    }

    @Test
    fun aClashWaitsForTheUsersAnswer() = runTest {
        file("src/a.txt", "new")
        file("dst/a.txt", "old")
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)
        vm.copy()
        vm.open(File(tmp.root, "dst"))

        vm.paste()
        assertEquals("a.txt", vm.state.value.conflict?.name)
        assertEquals("old", File(tmp.root, "dst/a.txt").readText()) // nothing happened yet
        // The question shows both files, and no other clash waits behind this one.
        assertEquals(3L, vm.state.value.conflict?.existing?.sizeBytes)
        assertEquals(3L, vm.state.value.conflict?.incoming?.sizeBytes)
        assertEquals(0, vm.state.value.conflict?.others)

        vm.resolveConflict(ConflictDecision(ConflictChoice.KeepBoth))
        vm.events.first()

        assertNull(vm.state.value.conflict)
        assertEquals("old", File(tmp.root, "dst/a.txt").readText())
        assertEquals("new", File(tmp.root, "dst/a (1).txt").readText())
    }

    @Test
    fun applyToAllAnswersOnlyOnceForSeveralClashes() = runTest {
        file("src/a.txt", "n1")
        file("src/b.txt", "n2")
        file("dst/a.txt", "o1")
        file("dst/b.txt", "o2")
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.selectAll()
        vm.copy()
        vm.open(File(tmp.root, "dst"))

        vm.paste()
        assertEquals("a.txt", vm.state.value.conflict?.name)
        assertEquals(1, vm.state.value.conflict?.others) // "apply to the other clash" is offered
        vm.resolveConflict(ConflictDecision(ConflictChoice.Replace, applyToAll = true))
        vm.events.first()

        assertNull(vm.state.value.conflict)
        assertEquals("n1", File(tmp.root, "dst/a.txt").readText())
        assertEquals("n2", File(tmp.root, "dst/b.txt").readText())
    }

    @Test
    fun noClashStartsWithoutAskingAnything() = runTest {
        file("src/a.txt", "data")
        File(tmp.root, "dst").mkdirs()
        val vm = viewModel()
        vm.open(File(tmp.root, "src"))
        vm.toggleSelection(File(tmp.root, "src/a.txt").path)
        vm.copy()
        vm.open(File(tmp.root, "dst"))

        vm.paste()

        assertNull(vm.state.value.conflict)
        assertEquals("data", File(tmp.root, "dst/a.txt").readText())
    }

    // --- delete, asked first ---

    @Test
    fun deletingAFileAsksFirstThenGoesToTheTrash() = runTest {
        val photo = file("a.txt", "data")
        val vm = viewModel()
        vm.toggleSelection(photo.path)

        vm.requestDelete()
        assertTrue(vm.state.value.confirmDelete)
        assertTrue(photo.exists())

        vm.deleteSelection()

        assertFalse(photo.exists())
        assertFalse(vm.state.value.confirmDelete)
        assertTrue(File(tmp.root, ".trash").walkTopDown().any { it.isFile && it.name == "a.txt" })
    }

    @Test
    fun refusingTheConfirmationLeavesTheFileWhereItIs() = runTest {
        val photo = file("a.txt", "data")
        val vm = viewModel()
        vm.toggleSelection(photo.path)
        vm.requestDelete()

        vm.dismissDelete()

        assertTrue(photo.exists())
        assertFalse(vm.state.value.confirmDelete)
        assertTrue(vm.state.value.selecting)
    }

    @Test
    fun deletingAFolderAsksForConfirmationFirst() = runTest {
        val folder = File(tmp.root, "album").apply { mkdirs() }
        file("album/one.txt")
        val vm = viewModel()
        vm.toggleSelection(folder.path)

        vm.requestDelete()
        assertTrue(vm.state.value.confirmDelete)
        assertTrue(folder.exists())

        vm.deleteSelection()
        assertFalse(folder.exists())
    }

    @Test
    fun dismissingTheDeleteConfirmationKeepsTheSelection() {
        val folder = File(tmp.root, "album").apply { mkdirs() }
        val vm = viewModel()
        vm.toggleSelection(folder.path)
        vm.requestDelete()

        vm.dismissDelete()

        assertFalse(vm.state.value.confirmDelete)
        assertTrue(vm.state.value.selecting)
    }

    // --- rename ---

    private fun select(vm: BrowserViewModel, vararg names: String) =
        names.forEach { vm.toggleSelection(File(tmp.root, it).path) }

    @Test
    fun renameNeedsExactlyOneSelectedItem() {
        file("a.txt")
        file("b.txt")
        val vm = viewModel()

        vm.requestRename()
        assertNull(vm.state.value.rename)

        select(vm, "a.txt", "b.txt")
        vm.requestRename()
        assertNull(vm.state.value.rename)
    }

    @Test
    fun renamingRenamesOnDiskAndReloads() {
        file("a.txt", "data")
        val vm = viewModel()
        select(vm, "a.txt")

        vm.requestRename()
        assertEquals("a.txt", vm.state.value.rename?.name)
        vm.setRenameText("b.txt")
        vm.confirmRename()

        assertNull(vm.state.value.rename)
        assertFalse(vm.state.value.selecting)
        assertEquals(listOf("b.txt"), names(vm))
        assertEquals("data", File(tmp.root, "b.txt").readText())
    }

    @Test
    fun aTakenNameKeepsTheDialogOpenWithAnError() {
        file("a.txt", "1")
        file("b.txt", "2")
        val vm = viewModel()
        select(vm, "a.txt")

        vm.requestRename()
        vm.setRenameText("b.txt")
        vm.confirmRename()

        assertEquals(NameProblem.Taken, vm.state.value.rename?.problem)
        assertEquals("1", File(tmp.root, "a.txt").readText())
        assertEquals("2", File(tmp.root, "b.txt").readText())
    }

    @Test
    fun typingClearsThePreviousErrorAndFlagsInvalidNames() {
        file("a.txt")
        val vm = viewModel()
        select(vm, "a.txt")
        vm.requestRename()

        vm.setRenameText("x/y")
        assertEquals(NameProblem.InvalidChars, vm.state.value.rename?.problem)

        vm.setRenameText("ok.txt")
        assertNull(vm.state.value.rename?.problem)

        vm.setRenameText("a.txt")
        assertNull(vm.state.value.rename?.problem) // unchanged: no message, confirm is just disabled
    }

    @Test
    fun confirmingAnInvalidNameDoesNothing() {
        file("a.txt")
        val vm = viewModel()
        select(vm, "a.txt")
        vm.requestRename()

        vm.setRenameText("  ")
        vm.confirmRename()

        assertNotNull(vm.state.value.rename)
        assertEquals(listOf("a.txt"), names(vm))
    }

    @Test
    fun dismissingRenameKeepsTheSelection() {
        file("a.txt")
        val vm = viewModel()
        select(vm, "a.txt")
        vm.requestRename()

        vm.dismissRename()

        assertNull(vm.state.value.rename)
        assertTrue(vm.state.value.selecting)
    }

    // --- the home page ---

    @Test
    fun theExplorerStartsOnTheHomePage() {
        assertTrue(viewModel().state.value.home)
    }

    @Test
    fun theHomeListsTheFourNewestRecentFilesThatStillExist() {
        val kept = (1..6).map { file("r$it.txt").path }
        val gone = File(tmp.root, "gone.txt").path

        val vm = viewModel(recents = flowOf(listOf(gone) + kept))

        assertEquals(kept.take(4), vm.state.value.homeRecents.map { it.path })
    }

    @Test
    fun searchingFromTheHomeSearchesTheWholeVolume() {
        file("sub/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "sub"))
        vm.goHome()

        vm.searchFromHome()

        assertFalse(vm.state.value.home)
        assertTrue(vm.state.value.searchOpen)
        assertEquals(tmp.root, vm.state.value.dir)
    }

    @Test
    fun leavingTheHomeReturnsToTheFolderTheTabWasIn() {
        file("sub/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "sub"))
        vm.goHome()
        assertTrue(vm.state.value.home)

        vm.leaveHome()

        assertFalse(vm.state.value.home)
        assertEquals(File(tmp.root, "sub"), vm.state.value.dir)
    }

    @Test
    fun openingAFolderLeavesTheHomeAndBackClimbsToIt() {
        file("sub/a.txt")
        val vm = viewModel()
        vm.open(File(tmp.root, "sub"))
        assertFalse(vm.state.value.home)

        assertTrue(vm.up()) // to the root of the storage
        assertFalse(vm.state.value.home)
        assertTrue(vm.up()) // to the home page
        assertTrue(vm.state.value.home)
        assertFalse(vm.up()) // the home page is where the app is left
    }

    @Test
    fun aViewOpenedFromTheHomeGoesBackToTheHome() {
        file("a.jpg")
        val vm = viewModel()
        vm.openType(TypeFilter.Images)
        assertFalse(vm.state.value.home)

        assertTrue(vm.up())

        assertTrue(vm.state.value.home)
        assertFalse(vm.state.value.inTypeView)

        vm.openFavourites()
        assertTrue(vm.up())
        assertTrue(vm.state.value.home)
        assertFalse(vm.state.value.favouritesView)
    }

    @Test
    fun goingHomeLeavesEverythingElse() {
        file("a.jpg")
        val vm = viewModel()
        vm.open(tmp.root)
        vm.openType(TypeFilter.Images)
        vm.toggleSelection(File(tmp.root, "a.jpg").path)

        vm.goHome()

        val state = vm.state.value
        assertTrue(state.home)
        assertFalse(state.inTypeView)
        assertTrue(state.selection.isEmpty())
        assertFalse(state.searchOpen)
    }

    @Test
    fun theCountsAreMadeAtStartAndWhenGoingHome() = runTest {
        var calls = 0
        val vm = viewModel(counter = { calls++; HomeCounts(mapOf(HomeEntry.Images to calls)) })
        assertEquals(1, vm.state.value.homeCounts[HomeEntry.Images])

        vm.open(tmp.root)
        vm.goHome()

        assertEquals(2, vm.state.value.homeCounts[HomeEntry.Images])
        vm.refresh()
        assertEquals(3, vm.state.value.homeCounts[HomeEntry.Images])
    }

    @Test
    fun theLayoutOfTheSettingsReachesTheState() {
        val layout = HomeLayout.Default.shown(HomeEntry.Pdf, false)
        val vm = viewModel(layout = flowOf(layout))
        assertEquals(layout, vm.state.value.homeLayout)
    }
}
