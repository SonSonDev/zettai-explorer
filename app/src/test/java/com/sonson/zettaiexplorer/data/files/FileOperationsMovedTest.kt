package com.sonson.zettaiexplorer.data.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** What [FileOperations] reports to the favourites: only a real move or rename, never a copy. */
class FileOperationsMovedTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private val moves = mutableListOf<Pair<String, String>>()

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
    }

    private fun ops(renameFile: (File, File) -> Boolean = { from, to -> from.renameTo(to) }) =
        FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }), renameFile) { from, to -> moves += from to to }

    private fun file(path: String) = File(root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    @Test
    fun aRenameIsReported() = runTest {
        val a = file("a.jpg")

        ops().rename(a.path, "b.jpg")

        assertEquals(listOf(a.path to File(root, "b.jpg").path), moves)
    }

    @Test
    fun aRefusedRenameIsNotReported() = runTest {
        val a = file("a.jpg")
        file("b.jpg")

        ops().rename(a.path, "b.jpg")

        assertEquals(emptyList<Pair<String, String>>(), moves)
    }

    @Test
    fun aMoveIsReportedWithTheFinalName() = runTest {
        val a = file("a.jpg")
        val dest = File(root, "Trips").apply { mkdirs() }

        ops().paste(Clipboard(listOf(a.path), ClipboardMode.Cut), dest, emptyMap())

        assertEquals(listOf(a.path to File(dest, "a.jpg").path), moves)
    }

    @Test
    fun aMoveByCopyAcrossVolumesIsReportedToo() = runTest {
        val a = file("a.jpg")
        val dest = File(root, "Trips").apply { mkdirs() }

        ops(renameFile = { _, _ -> false }).paste(Clipboard(listOf(a.path), ClipboardMode.Cut), dest, emptyMap())

        assertEquals(listOf(a.path to File(dest, "a.jpg").path), moves)
    }

    @Test
    fun aCopyIsNotReported() = runTest {
        val a = file("a.jpg")
        val dest = File(root, "Trips").apply { mkdirs() }

        ops().paste(Clipboard(listOf(a.path), ClipboardMode.Copy), dest, emptyMap())

        assertEquals(emptyList<Pair<String, String>>(), moves)
    }
}
