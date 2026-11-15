package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.FileType
import com.sonson.zettaiexplorer.domain.SearchQuery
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
    fun theAudioShortcutFindsSoundFilesAndNotVideos() = runTest {
        touch("song.mp3")
        touch("Music/Album/track.FLAC")
        touch("Recordings/voice.m4a")
        touch("clip.mp4")
        touch("notes.txt")

        assertEquals(listOf("track.FLAC", "song.mp3", "voice.m4a").sorted(), scanNames(TypeFilter.Audio))
        assertEquals(listOf("clip.mp4"), scanNames(TypeFilter.Videos))
    }

    @Test
    fun theHtmlShortcutFindsPagesWhateverTheirExtensionCaseAndNothingElse() = runTest {
        touch("index.html")
        touch("old/page.htm")
        touch("Shouty/PAGE.HTML")
        touch("notes.txt")
        touch("style.css")
        touch("doc.pdf")

        assertEquals(listOf("PAGE.HTML", "index.html", "page.htm"), scanNames(TypeFilter.Html))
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

    // --- scan by name ---

    private suspend fun searchNames(query: String, filter: TypeFilter? = null, showHidden: Boolean = false) =
        FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root), filter, showHidden, SearchQuery.of(query)).last().entries.map { it.name }.sorted()

    @Test
    fun aNameSearchFindsFilesAndFoldersAtAnyDepth() = runTest {
        touch("holiday-2024.jpg")
        touch("Trips/summer/holiday.png")
        touch("Trips/notes.txt")
        File(tmp.root, "Holiday photos").mkdirs()

        assertEquals(listOf("Holiday photos", "holiday-2024.jpg", "holiday.png"), searchNames("holiday"))
    }

    @Test
    fun aNameSearchIgnoresCaseAndAccents() = runTest {
        touch("Été 2024.jpg")
        touch("other.txt")

        assertEquals(listOf("Été 2024.jpg"), searchNames("ete"))
    }

    @Test
    fun aNameSearchNeedsEveryWord() = runTest {
        touch("holiday-2024.jpg")
        touch("holiday-2023.jpg")

        assertEquals(listOf("holiday-2024.jpg"), searchNames("2024 holiday"))
    }

    @Test
    fun aTypeAndANameTogetherKeepOnlyFilesOfThatTypeAndNeverFolders() = runTest {
        touch("holiday.jpg")
        touch("holiday.pdf")
        File(tmp.root, "holiday folder").mkdirs()

        assertEquals(listOf("holiday.jpg"), searchNames("holiday", filter = TypeFilter.Images))
    }

    @Test
    fun aNameSearchSkipsHiddenEntriesAndTheTrashLikeAnyScan() = runTest {
        touch("holiday.jpg")
        touch(".holiday-hidden.jpg")
        touch(".cache/holiday-inside.jpg")
        touch(".trash/1-0/holiday-trashed.jpg")

        assertEquals(listOf("holiday.jpg"), searchNames("holiday"))
        assertEquals(
            listOf(".holiday-hidden.jpg", "holiday-inside.jpg", "holiday.jpg"),
            searchNames("holiday", showHidden = true),
        )
    }

    @Test
    fun aNameSearchWithNoMatchEndsWithAnEmptyDoneSnapshot() = runTest {
        touch("report.pdf")

        val last = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root), null, false, SearchQuery.of("zzz")).last()

        assertTrue(last.done)
        assertTrue(last.entries.isEmpty())
    }

    @Test
    fun aScanWithNeitherTypeNorNameIsRefused() {
        val failure = runCatching {
            kotlinx.coroutines.runBlocking {
                FileSource(kotlinx.coroutines.Dispatchers.Unconfined).scan(listOf(tmp.root), null, false).last()
            }
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun aNameSearchCoversEveryRootItIsGiven() = runTest {
        // Outside tmp.root, as a second volume is: roots must not overlap.
        val other = java.nio.file.Files.createTempDirectory("second").toFile()
        touch("holiday-a.jpg")
        File(other, "holiday-b.jpg").writeText("x")

        val names = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root, other), null, false, SearchQuery.of("holiday")).last().entries.map { it.name }.sorted()

        assertEquals(listOf("holiday-a.jpg", "holiday-b.jpg"), names)
    }

    @Test
    fun measureOfAFileIsItsOwnSize() = runTest {
        val file = File(tmp.root, "a.bin").apply { writeText("12345") }

        assertEquals(TreeSize(5L, files = 1, folders = 0), FileSource(kotlinx.coroutines.Dispatchers.Unconfined).measure(file))
    }

    @Test
    fun measureOfAFolderCountsTheWholeTreeHiddenFilesIncluded() = runTest {
        File(tmp.root, "a/b").mkdirs()
        File(tmp.root, "one.txt").writeText("12")
        File(tmp.root, "a/.hidden").writeText("123")
        File(tmp.root, "a/b/deep.txt").writeText("1234")
        File(tmp.root, "empty").mkdir()

        val size = FileSource(kotlinx.coroutines.Dispatchers.Unconfined).measure(tmp.root)

        assertEquals(TreeSize(9L, files = 3, folders = 3), size)
    }

    @Test
    fun aMinimumSizeScansEveryFileAtLeastThatBig() = runTest {
        File(tmp.root, "sub").mkdir()
        File(tmp.root, "small.bin").writeBytes(ByteArray(10))
        File(tmp.root, "sub/big.bin").writeBytes(ByteArray(100))
        File(tmp.root, "exact.txt").writeBytes(ByteArray(50))

        val result = FileSource(kotlinx.coroutines.Dispatchers.Unconfined).scan(listOf(tmp.root), null, showHidden = false, minSizeBytes = 50).last()

        assertEquals(setOf("big.bin", "exact.txt"), result.entries.map { it.name }.toSet())
    }

    @Test
    fun anAcceptFunctionNarrowsTheScan() = runTest {
        File(tmp.root, "Screenshots").mkdir()
        File(tmp.root, "Screenshots/a.png").writeText("x")
        File(tmp.root, "b.png").writeText("x")

        val result = FileSource(kotlinx.coroutines.Dispatchers.Unconfined)
            .scan(listOf(tmp.root), TypeFilter.Images, showHidden = false, accept = { it.parentFile?.name == "Screenshots" }).last()

        assertEquals(listOf("a.png"), result.entries.map { it.name })
    }
}
