package com.sonson.zettaiexplorer.ui.viewer.media

import com.sonson.zettaiexplorer.data.favourites.FakeFavouriteDao
import com.sonson.zettaiexplorer.data.favourites.FavouriteStore
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.video.FrameGrabbing
import com.sonson.zettaiexplorer.data.tags.FakeItemTagDao
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.NameProblem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The media viewer's own list and its edits of the file on screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class MediaViewerViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val favourites = FavouriteStore(FakeFavouriteDao())
    private val tags = TagStore(FakeItemTagDao())

    /** Writes a marker instead of decoding a video; [works] false simulates a video that cannot be read. */
    private class FakeFrames(var works: Boolean = true) : FrameGrabbing {
        val asked = mutableListOf<Long>()

        override suspend fun grab(video: File, positionMs: Long, target: File): Boolean {
            asked += positionMs
            if (works) target.writeText("frame")
            return works
        }
    }

    private class FakeIndex : MediaIndex {
        val rescanned = mutableListOf<String>()
        override suspend fun all(): List<IndexedMedia> = emptyList()
        override suspend fun rescan(paths: List<String>) {
            rescanned += paths
        }
    }

    private val frames = FakeFrames()
    private val index = FakeIndex()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(): MediaViewerViewModel {
        val operations = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) }), onMoved = { from, to ->
            favourites.moved(from, to)
            tags.moved(from, to)
        })
        return MediaViewerViewModel(operations, favourites, tags, CoroutineScope(Dispatchers.Unconfined), frames, index)
    }

    private fun file(name: String) = File(tmp.root, name).apply { parentFile!!.mkdirs(); writeText("x") }

    private fun entry(file: File, type: FileType = FileType.Image) = FileEntry(file.path, file.name, type, 1, 1)

    private fun names(vm: MediaViewerViewModel) = vm.state.value.entries.map { it.name }

    @Test
    fun onlyImagesGifsAndVideosAreKeptInTheirOrder() {
        val vm = viewModel()

        vm.open(
            listOf(
                entry(file("a.jpg")), entry(file("doc.pdf"), FileType.Pdf), entry(file("b.mp4"), FileType.Video),
                entry(file("folder"), FileType.Folder), entry(file("c.gif"), FileType.Gif), entry(file("gone.jpg")).copy(missing = true),
            ),
        )

        assertEquals(listOf("a.jpg", "b.mp4", "c.gif"), names(vm))
        assertTrue(vm.state.value.opened)
    }

    @Test
    fun openingASecondTimeKeepsTheListWeHave() {
        val vm = viewModel()
        vm.open(listOf(entry(file("a.jpg"))))

        vm.open(listOf(entry(file("b.jpg"))))

        assertEquals(listOf("a.jpg"), names(vm))
    }

    @Test
    fun theFavouriteFollowsTheStoreBothWays() {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))

        vm.toggleFavourite(a.path)
        assertEquals(setOf(a.path), vm.state.value.favourites)

        vm.toggleFavourite(a.path)
        assertEquals(emptySet<String>(), vm.state.value.favourites)
    }

    @Test
    fun aTagIsAddedToTheFileOnScreenAndToggledOff() {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        vm.openTags(a.path)

        vm.createTag("voyage")
        assertEquals(listOf("voyage"), vm.state.value.tags[a.path])
        assertEquals(listOf("voyage"), vm.state.value.allTags)

        vm.toggleTag("voyage")
        assertEquals(null, vm.state.value.tags[a.path])
        vm.closeTags()
        assertEquals(null, vm.state.value.tagging)
    }

    @Test
    fun deletingAsksFirstThenGoesToTheTrashAndLeavesTheList() = runBlocking {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a), entry(b)))

        vm.requestDelete(a.path)
        assertEquals(a.path, vm.state.value.confirmDelete)
        assertTrue(a.exists())
        assertEquals(listOf("a.jpg", "b.jpg"), names(vm))

        vm.confirmDelete()

        assertFalse(a.exists())
        assertEquals(listOf("b.jpg"), names(vm))
        assertTrue(vm.state.value.changed)
        assertEquals(null, vm.state.value.confirmDelete)
    }

    @Test
    fun refusingTheConfirmationKeepsTheFileInTheList() = runBlocking {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        vm.requestDelete(a.path)

        vm.dismissDelete()
        vm.confirmDelete()

        assertTrue(a.exists())
        assertEquals(listOf("a.jpg"), names(vm))
        assertFalse(vm.state.value.changed)
    }

    @Test
    fun aReleasedViewerStopsFollowingTheStars() = runBlocking {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        favourites.add(listOf(a.path))
        assertEquals(setOf(a.path), vm.state.value.favourites)

        vm.release()
        favourites.remove(listOf(a.path))

        assertEquals(setOf(a.path), vm.state.value.favourites)
    }

    @Test
    fun deletingTheLastOneLeavesAnEmptyOpenedList() {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))

        vm.requestDelete(a.path)
        vm.confirmDelete()

        assertTrue(vm.state.value.opened)
        assertTrue(vm.state.value.entries.isEmpty())
    }

    @Test
    fun aRenameChangesTheNameKeepsTheStarAndTheType() {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        vm.toggleFavourite(a.path)
        vm.requestRename(a.path)
        vm.setRenameText("holiday.jpg")

        vm.confirmRename()

        val renamed = File(tmp.root, "holiday.jpg")
        assertTrue(renamed.exists())
        assertEquals(listOf("holiday.jpg"), names(vm))
        assertEquals(setOf(renamed.path), vm.state.value.favourites)
        assertEquals(null, vm.state.value.rename)
        assertTrue(vm.state.value.changed)
    }

    @Test
    fun aTakenNameIsRefusedAndTheDialogStaysOpen() {
        val a = file("a.jpg")
        file("b.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        vm.requestRename(a.path)
        vm.setRenameText("b.jpg")

        vm.confirmRename()

        assertTrue(a.exists())
        assertEquals(NameProblem.Taken, vm.state.value.rename?.problem)
        assertFalse(vm.state.value.changed)
    }

    @Test
    fun renamingToANonMediaExtensionTakesTheFileOutOfTheViewer() {
        val a = file("a.jpg")
        val b = file("b.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a), entry(b)))
        vm.requestRename(a.path)
        vm.setRenameText("a.txt")

        vm.confirmRename()

        assertEquals(listOf("b.jpg"), names(vm))
    }

    @Test
    fun anInvalidNameNeverReachesTheFileSystem() {
        val a = file("a.jpg")
        val vm = viewModel()
        vm.open(listOf(entry(a)))
        vm.requestRename(a.path)
        vm.setRenameText("bad/name.jpg")

        vm.confirmRename()

        assertTrue(a.exists())
        assertEquals(NameProblem.InvalidChars, vm.state.value.rename?.problem)
    }

    @Test
    fun aCapturedFrameIsSavedNextToTheVideoWithItsDate() = runBlocking {
        val video = file("clip.mp4").also { it.setLastModified(1_700_000_000_000L) }
        val vm = viewModel()

        vm.captureFrame(video.path, 65_000L)

        assertEquals(MediaEvent.FrameSaved("clip-frame-1m05s.jpg"), vm.events.first())
        val saved = File(tmp.root, "clip-frame-1m05s.jpg")
        assertEquals("frame", saved.readText())
        assertEquals(1_700_000_000_000L, saved.lastModified())
        assertEquals(listOf(65_000L), frames.asked)
        assertEquals(listOf(saved.path), index.rescanned)
        assertFalse(File(tmp.root, ".clip-frame-1m05s.jpg.part").exists())
        assertEquals("x", video.readText())
    }

    @Test
    fun aTakenFrameNameGetsANumberAndNothingIsOverwritten() = runBlocking {
        val video = file("clip.mp4")
        File(tmp.root, "clip-frame-0m03s.jpg").writeText("older")
        val vm = viewModel()

        vm.captureFrame(video.path, 3_000L)

        assertEquals(MediaEvent.FrameSaved("clip-frame-0m03s (1).jpg"), vm.events.first())
        assertEquals("older", File(tmp.root, "clip-frame-0m03s.jpg").readText())
    }

    @Test
    fun aVideoThatCannotBeReadLeavesNothingBehind() = runBlocking {
        val video = file("clip.mp4")
        frames.works = false
        val vm = viewModel()

        vm.captureFrame(video.path, 1_000L)

        assertEquals(MediaEvent.FrameFailed, vm.events.first())
        assertTrue(tmp.root.listFiles()!!.map { it.name }.sorted() == listOf("clip.mp4"))
        assertTrue(index.rescanned.isEmpty())
    }
}
