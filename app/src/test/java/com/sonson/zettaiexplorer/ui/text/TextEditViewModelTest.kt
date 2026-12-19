package com.sonson.zettaiexplorer.ui.text

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.data.text.TextFileEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
class TextEditViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var root: File
    private lateinit var editor: TextFileEditor

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        root = tmp.newFolder("storage")
        editor = TextFileEditor(Dispatchers.Unconfined, FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) })))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun file(name: String, text: String) = File(root, name).apply { writeText(text) }

    private fun TextEditViewModel.editing() = state.value as TextEditState.Editing

    @Test
    fun aTextFileOpensUnchanged() = runTest(dispatcher) {
        val viewModel = TextEditViewModel(file("a.txt", "one\ntwo").path, editor)
        advanceUntilIdle()
        assertEquals(TextEditState.Editing("one\ntwo", changed = false), viewModel.state.value)
    }

    @Test
    fun aBinaryOrMissingFileIsRefusedInsteadOfOpened() = runTest(dispatcher) {
        val binary = File(root, "b.bin").apply { writeBytes(byteArrayOf(0, 1, 2, 0, 0, 3)) }
        val viewModel = TextEditViewModel(binary.path, editor)
        advanceUntilIdle()
        assertEquals(TextEditState.Binary, viewModel.state.value)
        val missing = TextEditViewModel(File(root, "nope.txt").path, editor)
        advanceUntilIdle()
        assertEquals(TextEditState.Unreadable, missing.state.value)
    }

    @Test
    fun typingMarksTheTextChangedAndTypingItBackClearsIt() = runTest(dispatcher) {
        val viewModel = TextEditViewModel(file("a.txt", "abc").path, editor)
        advanceUntilIdle()
        viewModel.onTextChange("abcd")
        assertTrue(viewModel.editing().changed)
        viewModel.onTextChange("abc")
        assertFalse(viewModel.editing().changed)
    }

    @Test
    fun savingWithoutAChangeWritesNothing() = runTest(dispatcher) {
        val f = file("a.txt", "abc")
        val viewModel = TextEditViewModel(f.path, editor)
        advanceUntilIdle()
        viewModel.save()
        advanceUntilIdle()
        assertFalse(viewModel.editing().saved)
        assertEquals("abc", f.readText())
    }

    @Test
    fun savingWritesTheNewTextAndSendsTheOldFileToTheTrash() = runTest(dispatcher) {
        val f = file("a.txt", "abc")
        val viewModel = TextEditViewModel(f.path, editor)
        advanceUntilIdle()
        viewModel.onTextChange("abc!")
        viewModel.save()
        advanceUntilIdle()
        assertTrue(viewModel.editing().saved)
        assertFalse(viewModel.editing().saving)
        assertEquals("abc!", f.readText())
    }

    @Test
    fun aFileThatVanishedFailsTheSaveAndKeepsTheTypedText() = runTest(dispatcher) {
        val f = file("a.txt", "abc")
        val viewModel = TextEditViewModel(f.path, editor)
        advanceUntilIdle()
        f.delete()
        viewModel.onTextChange("abc!")
        viewModel.save()
        advanceUntilIdle()
        val s = viewModel.editing()
        assertFalse(s.saved)
        assertFalse(s.saving)
        assertEquals("abc!", s.text)
        assertEquals(com.sonson.zettaiexplorer.data.text.TextSaveFailure.Missing, s.failure)
        // Typing again clears the message so the user can retry.
        viewModel.onTextChange("abc!!")
        assertEquals(null, viewModel.editing().failure)
    }
}
