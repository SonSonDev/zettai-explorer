package com.sonson.zettaiexplorer.ui.editor

import android.graphics.Bitmap
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.gallery.MediaIndex
import com.sonson.zettaiexplorer.data.images.ImageEditing
import com.sonson.zettaiexplorer.data.images.OpenedImage
import com.sonson.zettaiexplorer.data.images.SaveFailure
import com.sonson.zettaiexplorer.data.images.SaveOutcome
import com.sonson.zettaiexplorer.domain.HiddenZone
import com.sonson.zettaiexplorer.domain.ImageEdit
import com.sonson.zettaiexplorer.domain.IndexedMedia
import com.sonson.zettaiexplorer.domain.SaveFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

/**
 * The editor's saving: how a copy is named, how a replacement swaps the file, what happens when it fails. The picture work itself (decoding,
 * turning, encoding) needs the platform and is replaced by a fake that only writes a marker file.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ImageEditorViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class Call(val edit: ImageEdit, val format: SaveFormat, val target: File, val keepDate: Boolean, val withLocation: Boolean)

    private class FakeEditor(var outcome: SaveOutcome = SaveOutcome.Saved) : ImageEditing {
        val calls = mutableListOf<Call>()

        // Nothing can be decoded here (no Bitmap off a device): the screen would show "could not open", saving still works.
        override suspend fun open(file: File, maxSide: Int): OpenedImage? = null

        override fun turned(source: Bitmap, edit: ImageEdit): Bitmap = source

        override fun hidden(source: Bitmap, zones: List<HiddenZone>): Bitmap = source

        override suspend fun save(source: File, edit: ImageEdit, format: SaveFormat, target: File, keepDate: Boolean, withLocation: Boolean): SaveOutcome {
            calls += Call(edit, format, target, keepDate, withLocation)
            if (outcome == SaveOutcome.Saved) target.writeText("edited")
            return outcome
        }
    }

    private class FakeIndex : MediaIndex {
        val rescanned = mutableListOf<String>()
        override suspend fun all(): List<IndexedMedia> = emptyList()
        override suspend fun rescan(paths: List<String>) {
            rescanned += paths
        }
    }

    private val editor = FakeEditor()
    private val index = FakeIndex()
    private var rewritten = 0

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun file(name: String, text: String = "original") = File(tmp.root, name).apply { writeText(text) }

    private fun viewModel(path: String): ImageEditorViewModel = ImageEditorViewModel(
        path, editor, FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(tmp.root) })), index, CoroutineScope(Dispatchers.Unconfined),
        onPictureRewritten = { rewritten++ },
    )

    private fun ImageEditorViewModel.next(): EditorEvent = runBlocking { events.first() }

    @Test
    fun anUntouchedPictureIsNotSaved() {
        val vm = viewModel(file("photo.jpg").path)

        vm.saveCopy()
        vm.replaceOriginal()

        assertTrue(editor.calls.isEmpty())
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun aCopyIsNamedAfterWhatItChangedAndTheOriginalIsLeftAlone() {
        val photo = file("photo.jpg")
        val vm = viewModel(photo.path)
        vm.rotateRight()

        vm.saveCopy()

        val event = vm.next() as EditorEvent.Done
        assertEquals(EditOutcome.Copy("photo-rotate.jpg"), event.outcome)
        assertEquals("edited", File(tmp.root, "photo-rotate.jpg").readText())
        assertEquals("original", photo.readText())
        assertEquals(listOf(File(tmp.root, "photo-rotate.jpg").path), index.rescanned)
        val call = editor.calls.single()
        assertEquals(File(tmp.root, "photo-rotate.jpg"), call.target)
        assertEquals(SaveFormat.Jpeg, call.format)
        assertTrue(call.keepDate)
        assertTrue(call.withLocation)
        assertEquals(0, rewritten)
    }

    @Test
    fun aNameThatIsTakenGetsANumber() {
        val photo = file("photo.jpg")
        file("photo-rotate.jpg", "an older copy")
        val vm = viewModel(photo.path)
        vm.rotateRight()

        vm.saveCopy()

        assertEquals(EditOutcome.Copy("photo-rotate (1).jpg"), (vm.next() as EditorEvent.Done).outcome)
        assertEquals("an older copy", File(tmp.root, "photo-rotate.jpg").readText())
    }

    @Test
    fun aPngStaysAPngWithItsOwnTags() {
        val vm = viewModel(file("shot.png").path)
        vm.rotateLeft()
        vm.flipHorizontally()

        vm.saveCopy()

        assertEquals(EditOutcome.Copy("shot-rotate-flip.png"), (vm.next() as EditorEvent.Done).outcome)
        assertEquals(SaveFormat.Png, editor.calls.single().format)
    }

    @Test
    fun replacingSendsTheOriginalToTheTrashAndKeepsTheName() {
        val photo = file("photo.jpg")
        val vm = viewModel(photo.path)
        vm.rotateRight()

        vm.replaceOriginal()

        val outcome = (vm.next() as EditorEvent.Done).outcome as EditOutcome.Replaced
        assertEquals("photo.jpg", outcome.name)
        assertEquals(photo.path, outcome.originalPath)
        assertEquals(photo.path, outcome.path)
        assertTrue(outcome.originalItems.isNotEmpty())
        assertEquals("edited", photo.readText())
        assertTrue(File(tmp.root, ".trash").walkTopDown().any { it.isFile && it.name == "photo.jpg" && it.readText() == "original" })
        assertFalse(editor.calls.single().keepDate)
        assertEquals(1, rewritten)
        assertEquals(listOf(photo.path, photo.path), index.rescanned)
        // The temporary name it was written under is gone.
        assertFalse(File(tmp.root, ".photo.jpg.edit").exists())
    }

    @Test
    fun aFailedSaveIsReportedLeavesNothingAndCanBeTriedAgain() {
        val photo = file("photo.jpg")
        val vm = viewModel(photo.path)
        vm.rotateRight()
        editor.outcome = SaveOutcome.Failed(SaveFailure.TooBig)

        vm.saveCopy()

        assertEquals(SaveFailure.TooBig, (vm.next() as EditorEvent.Failed).reason)
        assertFalse(vm.state.value.saving)
        assertFalse(File(tmp.root, "photo-rotate.jpg").exists())

        editor.outcome = SaveOutcome.Saved
        vm.saveCopy()

        assertEquals(EditOutcome.Copy("photo-rotate.jpg"), (vm.next() as EditorEvent.Done).outcome)
    }

    @Test
    fun aReplacementWhoseOriginalCannotBeTrashedFailsAndCleansUp() {
        val vm = viewModel(File(tmp.root, "ghost.jpg").path)
        vm.rotateRight()

        vm.replaceOriginal()

        assertEquals(SaveFailure.CouldNotWrite, (vm.next() as EditorEvent.Failed).reason)
        assertFalse(File(tmp.root, ".ghost.jpg.edit").exists())
        assertFalse(File(tmp.root, "ghost.jpg").exists())
        assertEquals(0, rewritten)
        assertFalse(vm.state.value.saving)
    }
}
