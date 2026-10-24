package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.TypeFilter
import kotlinx.coroutines.flow.last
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

    // --- scan by type ---

    private fun touch(path: String) = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText("x") }

    private suspend fun scanNames(filter: TypeFilter, showHidden: Boolean = false) =
        FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root), filter, showHidden).last().entries.map { it.name }.sorted()

    @Test
    fun scanFindsTheTypeInNestedFoldersOnly() = runTest {
        touch("a.jpg")
        touch("DCIM/Camera/b.png")
        touch("DCIM/c.gif")
        touch("doc.pdf")
        touch("notes.txt")
        touch("Movies/clip.mp4")

        assertEquals(listOf("a.jpg", "b.png", "c.gif"), scanNames(TypeFilter.Images))
        assertEquals(listOf("clip.mp4"), scanNames(TypeFilter.Videos))
        assertEquals(listOf("doc.pdf"), scanNames(TypeFilter.Pdf))
    }

    @Test
    fun scanSkipsHiddenFilesAndFoldersUnlessAsked() = runTest {
        touch("visible.jpg")
        touch(".hidden.jpg")
        touch(".cache/inside.jpg")

        assertEquals(listOf("visible.jpg"), scanNames(TypeFilter.Images))
        assertEquals(listOf("inside.jpg", "visible.jpg", ".hidden.jpg").sorted(), scanNames(TypeFilter.Images, showHidden = true))
    }

    @Test
    fun scanNeverLooksInsideTheTrashEvenWhenHiddenFilesAreShown() = runTest {
        touch("keep.jpg")
        touch(".trash/123/deleted.jpg")

        assertEquals(listOf("keep.jpg"), scanNames(TypeFilter.Images, showHidden = true))
    }

    @Test
    fun scanOfAnEmptyTreeEndsWithAnEmptyDoneSnapshot() = runTest {
        val last = FileSource(kotlinx.coroutines.Dispatchers.Unconfined).scan(listOf(tmp.root), TypeFilter.Apk, false).last()

        assertTrue(last.done)
        assertTrue(last.entries.isEmpty())
    }

    @Test
    fun scanReportsFullEntriesWithPathAndSize() = runTest {
        File(tmp.root, "a").mkdir()
        File(tmp.root, "a/app.apk").writeText("12345")

        val entry = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root), TypeFilter.Apk, false).last().entries.single()

        assertEquals(File(tmp.root, "a/app.apk").path, entry.path)
        assertEquals(5L, entry.sizeBytes)
        assertEquals(FileType.Apk, entry.type)
    }
}
