package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.FileType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileSourceTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun listsFilesAndFoldersWithTypesAndSizes() = runTest {
        File(tmp.root, "sub").mkdir()
        File(tmp.root, "a.pdf").writeText("12345")
        val result = FileSource(kotlinx.coroutines.Dispatchers.Unconfined).list(tmp.root, showHidden = false)

        val entries = (result as ListResult.Success).entries.associateBy { it.name }
        assertEquals(FileType.Folder, entries.getValue("sub").type)
        assertEquals(FileType.Pdf, entries.getValue("a.pdf").type)
        assertEquals(5L, entries.getValue("a.pdf").sizeBytes)
    }

    @Test
    fun hiddenFilesAreFilteredUnlessRequested() = runTest {
        File(tmp.root, ".secret").writeText("x")
        File(tmp.root, "visible.txt").writeText("x")
        val source = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)

        val without = (source.list(tmp.root, showHidden = false) as ListResult.Success).entries.map { it.name }
        val with = (source.list(tmp.root, showHidden = true) as ListResult.Success).entries.map { it.name }.toSet()

        assertEquals(listOf("visible.txt"), without)
        assertEquals(setOf(".secret", "visible.txt"), with)
    }

    @Test
    fun missingFolderIsReportedNotThrown() = runTest {
        val result = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .list(File(tmp.root, "nope"), showHidden = false)
        assertTrue(result is ListResult.NotADirectory)
    }
}
