package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.NameProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOperationsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var trashDir: File
    private lateinit var ops: FileOperations

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        trashDir = File(root, ".trash")
        ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }))
    }

    private fun file(path: String, text: String = "x") =
        File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun dir(path: String) = File(root, path).apply { mkdirs() }

    /** Every source gets [choice] when it clashes: what the UI builds after asking the user. */
    private fun everyClash(choice: ConflictChoice, sources: List<File>): Map<String, ConflictChoice> =
        sources.associate { it.name to choice }

    private suspend fun paste(mode: ClipboardMode, sources: List<File>, dest: File, choice: ConflictChoice? = null) =
        ops.paste(Clipboard(sources.map { it.path }, mode), dest, choice?.let { everyClash(it, sources) }.orEmpty())

    @Test
    fun copyKeepsTheSource() = runTest {
        val source = file("a/photo.jpg", "data")
        val dest = dir("b")

        val result = paste(ClipboardMode.Copy, listOf(source), dest, ConflictChoice.Skip)

        assertEquals(1, result.done)
        assertEquals("data", File(dest, "photo.jpg").readText())
        assertTrue(source.exists())
    }

    @Test
    fun moveRemovesTheSource() = runTest {
        val source = file("a/photo.jpg", "data")
        val dest = dir("b")

        val result = paste(ClipboardMode.Cut, listOf(source), dest, ConflictChoice.Skip)

        assertEquals(1, result.done)
        assertEquals("data", File(dest, "photo.jpg").readText())
        assertFalse(source.exists())
    }

    @Test
    fun foldersAreCopiedWithTheirContent() = runTest {
        file("album/one.txt", "1")
        file("album/sub/two.txt", "22")
        val dest = dir("out")

        val result = paste(ClipboardMode.Copy, listOf(File(root, "album")), dest, ConflictChoice.Skip)

        assertEquals(1, result.done)
        assertEquals("1", File(dest, "album/one.txt").readText())
        assertEquals("22", File(dest, "album/sub/two.txt").readText())
        assertTrue(File(root, "album/one.txt").exists())
    }

    @Test
    fun noPartialFilesAreLeftBehind() = runTest {
        val dest = dir("b")
        paste(ClipboardMode.Copy, listOf(file("a/photo.jpg")), dest, ConflictChoice.Skip)
        assertEquals(listOf("photo.jpg"), dest.list()!!.toList())
    }

    @Test
    fun skipLeavesBothFilesUntouched() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = dir("b")
        file("b/photo.jpg", "old")

        val result = paste(ClipboardMode.Cut, listOf(source), dest, ConflictChoice.Skip)

        assertEquals(1, result.skipped)
        assertEquals("old", File(dest, "photo.jpg").readText())
        assertTrue(source.exists())
    }

    @Test
    fun keepBothRenamesTheNewcomer() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = dir("b")
        file("b/photo.jpg", "old")

        paste(ClipboardMode.Copy, listOf(source), dest, ConflictChoice.KeepBoth)

        assertEquals("old", File(dest, "photo.jpg").readText())
        assertEquals("new", File(dest, "photo (1).jpg").readText())
    }

    @Test
    fun replaceSendsTheOldFileToTheTrash() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = dir("b")
        file("b/photo.jpg", "old")

        val result = paste(ClipboardMode.Copy, listOf(source), dest, ConflictChoice.Replace)

        assertEquals("new", File(dest, "photo.jpg").readText())
        assertEquals(1, result.trashed.size)
        // The replaced file can be brought back.
        assertEquals("old", File(trashDir, "${result.trashed[0].id}/photo.jpg").readText())
    }

    @Test
    fun conflictsListTheClashingNamesOnly() = runTest {
        val dest = dir("b")
        file("b/one.txt")
        val sources = listOf(file("a/one.txt"), file("a/two.txt"))

        assertEquals(listOf("one.txt"), ops.findConflicts(Clipboard(sources.map { it.path }, ClipboardMode.Copy), dest))
    }

    @Test
    fun theSameFolderIsNeverAConflict() = runTest {
        val source = file("a/one.txt")

        val clipboard = Clipboard(listOf(source.path), ClipboardMode.Copy)
        assertTrue(ops.findConflicts(clipboard, source.parentFile!!).isEmpty())
    }

    @Test
    fun aClashWithoutADecisionKeepsBothAndNeverOverwrites() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = dir("b")
        file("b/photo.jpg", "old")

        paste(ClipboardMode.Copy, listOf(source), dest)

        assertEquals("old", File(dest, "photo.jpg").readText())
        assertEquals("new", File(dest, "photo (1).jpg").readText())
    }

    @Test
    fun aDecisionAppliesPerName() = runTest {
        val dest = dir("b")
        file("b/one.txt", "old1")
        file("b/two.txt", "old2")
        val sources = listOf(file("a/one.txt", "n1"), file("a/two.txt", "n2"))

        val result = ops.paste(
            Clipboard(sources.map { it.path }, ClipboardMode.Copy),
            dest,
            mapOf("one.txt" to ConflictChoice.Replace, "two.txt" to ConflictChoice.Skip),
        )

        assertEquals("n1", File(dest, "one.txt").readText())
        assertEquals("old2", File(dest, "two.txt").readText())
        assertEquals(1, result.skipped)
    }

    @Test
    fun applyToAllReplacesEverything() = runTest {
        val dest = dir("b")
        file("b/one.txt", "old1")
        file("b/two.txt", "old2")
        val sources = listOf(file("a/one.txt", "n1"), file("a/two.txt", "n2"))

        val result = paste(ClipboardMode.Copy, sources, dest, ConflictChoice.Replace)

        assertEquals(2, result.done)
        assertEquals("n1", File(dest, "one.txt").readText())
        assertEquals("n2", File(dest, "two.txt").readText())
    }

    @Test
    fun copyingIntoTheSameFolderDuplicates() = runTest {
        val source = file("a/photo.jpg", "data")

        val result = paste(ClipboardMode.Copy, listOf(source), source.parentFile!!, ConflictChoice.Skip)

        assertEquals(1, result.done)
        assertEquals("data", File(source.parentFile, "photo (1).jpg").readText())
        assertEquals("data", source.readText())
    }

    @Test
    fun movingIntoTheSameFolderDoesNothing() = runTest {
        val source = file("a/photo.jpg", "data")

        val result = paste(ClipboardMode.Cut, listOf(source), source.parentFile!!, ConflictChoice.Skip)

        assertEquals(0, result.done)
        assertEquals(1, result.skipped)
        assertEquals("data", source.readText())
    }

    @Test
    fun aFolderCannotBePastedIntoItself() = runTest {
        file("album/one.txt")
        val inside = dir("album/sub")

        val result = paste(ClipboardMode.Cut, listOf(File(root, "album")), inside, ConflictChoice.Skip)

        assertEquals(listOf(FailureReason.DestinationInsideSource), result.failures.map { it.reason })
        assertTrue(File(root, "album/one.txt").exists())
    }

    @Test
    fun aMissingSourceIsReportedAndOthersContinue() = runTest {
        val good = file("a/good.txt")
        val dest = dir("b")

        val result = paste(ClipboardMode.Copy, listOf(File(root, "a/ghost.txt"), good), dest, ConflictChoice.Skip)

        assertEquals(1, result.done)
        assertEquals(listOf(FailureReason.SourceMissing), result.failures.map { it.reason })
        assertTrue(File(dest, "good.txt").exists())
    }

    @Test
    fun deleteThenRestoreRoundTrips() = runTest {
        val source = file("a/photo.jpg", "data")

        val trashed = ops.delete(listOf(source.path))
        assertFalse(source.exists())

        ops.restore(trashed)
        assertEquals("data", source.readText())
    }

    @Test
    fun copyTreeFailureLeavesNothingAtTheTarget() {
        val source = file("a/photo.jpg")
        // The target's parent is a regular file, so creating the target must fail.
        val blocker = file("blocker", "x")

        val ok = copyTree(source, File(blocker, "photo.jpg"))

        assertFalse(ok)
        assertTrue(source.exists())
    }

    // --- rename ---

    @Test
    fun renameKeepsContentAndStaysInTheFolder() = runTest {
        val source = file("a/photo.jpg", "data")

        val result = ops.rename(source.path, "holiday.jpg")

        assertEquals(RenameResult.Renamed(File(source.parentFile, "holiday.jpg").path), result)
        assertFalse(source.exists())
        assertEquals("data", File(source.parentFile, "holiday.jpg").readText())
    }

    @Test
    fun renameRefusesATakenNameAndTouchesNothing() = runTest {
        val source = file("a/one.txt", "1")
        val other = file("a/two.txt", "2")

        val result = ops.rename(source.path, "two.txt")

        assertEquals(RenameResult.Invalid(NameProblem.Taken), result)
        assertEquals("1", source.readText())
        assertEquals("2", other.readText())
    }

    @Test
    fun renameRejectsInvalidNamesWithoutTouchingDisk() = runTest {
        val source = file("a/one.txt")

        assertEquals(RenameResult.Invalid(NameProblem.InvalidChars), ops.rename(source.path, "x/y"))
        assertEquals(RenameResult.Invalid(NameProblem.Empty), ops.rename(source.path, " "))
        assertEquals(RenameResult.Invalid(NameProblem.Unchanged), ops.rename(source.path, "one.txt"))
        assertTrue(source.exists())
    }

    @Test
    fun createFolderMakesAnEmptyFolderInsideTheParent() = runTest {
        val result = ops.createFolder(root, "Trip")

        assertEquals(CreateFolderResult.Created(File(root, "Trip").path), result)
        assertTrue(File(root, "Trip").isDirectory)
    }

    @Test
    fun createFolderRefusesATakenNameAndTouchesNothing() = runTest {
        val existingFile = file("Trip", "keep")
        assertEquals(CreateFolderResult.Invalid(NameProblem.Taken), ops.createFolder(root, "Trip"))
        assertEquals("keep", existingFile.readText())

        File(root, "Docs").mkdir()
        file("Docs/a.txt", "1")
        assertEquals(CreateFolderResult.Invalid(NameProblem.Taken), ops.createFolder(root, "Docs"))
        assertEquals("1", File(root, "Docs/a.txt").readText())
    }

    @Test
    fun createFolderRejectsInvalidNames() = runTest {
        assertEquals(CreateFolderResult.Invalid(NameProblem.Empty), ops.createFolder(root, " "))
        assertEquals(CreateFolderResult.Invalid(NameProblem.InvalidChars), ops.createFolder(root, "a/b"))
        assertEquals(CreateFolderResult.Invalid(NameProblem.ReservedDots), ops.createFolder(root, ".."))
    }

    @Test
    fun createFileMakesAnEmptyFileWithAnyExtension() = runTest {
        for (name in listOf("notes.txt", ".env", "Makefile", "data.foo")) {
            assertEquals(CreateFolderResult.Created(File(root, name).path), ops.createFile(root, name))
            assertTrue(File(root, name).isFile)
            assertEquals(0L, File(root, name).length())
        }
    }

    @Test
    fun createFileNeverOverwritesAnExistingEntry() = runTest {
        val existing = file("a.txt", "keep")
        File(root, "Docs").mkdir()
        assertEquals(CreateFolderResult.Invalid(NameProblem.Taken), ops.createFile(root, "a.txt"))
        assertEquals(CreateFolderResult.Invalid(NameProblem.Taken), ops.createFile(root, "Docs"))
        assertEquals("keep", existing.readText())
        assertEquals(CreateFolderResult.Invalid(NameProblem.InvalidChars), ops.createFile(root, "a/b.txt"))
    }

    @Test
    fun renameOfAMissingFileReportsIt() = runTest {
        assertEquals(RenameResult.SourceMissing, ops.rename(File(root, "gone.txt").path, "x.txt"))
    }

    @Test
    fun renameWorksOnFolders() = runTest {
        file("album/one.txt", "1")

        val result = ops.rename(File(root, "album").path, "trip")

        assertTrue(result is RenameResult.Renamed)
        assertEquals("1", File(root, "trip/one.txt").readText())
    }

    @Test
    fun aResumedRunDoesNotDuplicateTheItemThatWasAlreadyCopied() = runTest {
        val source = file("a/one.txt", "same")
        val dest = dir("b")
        file("b/one.txt", "same") // the killed run copied it but died before recording it

        val result = ops.paste(Clipboard(listOf(source.path), ClipboardMode.Copy), dest, resuming = true)

        assertEquals(1, result.done)
        assertEquals(listOf("one.txt"), dest.list()!!.toList())
    }

    @Test
    fun aResumedRunStillTreatsADifferentFileWithTheSameNameAsAClash() = runTest {
        val source = file("a/one.txt", "new content")
        val dest = dir("b")
        file("b/one.txt", "old")

        ops.paste(Clipboard(listOf(source.path), ClipboardMode.Copy), dest, resuming = true)

        assertEquals("old", File(dest, "one.txt").readText())
        assertEquals("new content", File(dest, "one (1).txt").readText())
    }

    @Test
    fun withoutResumingAnIdenticalNameIsAClash() = runTest {
        val source = file("a/one.txt", "same")
        val dest = dir("b")
        file("b/one.txt", "same")

        ops.paste(Clipboard(listOf(source.path), ClipboardMode.Copy), dest)

        assertEquals(listOf("one (1).txt", "one.txt"), dest.list()!!.sorted())
    }

    // --- cross-volume move (the same-volume rename fails, so the copy fallback runs) ---

    private fun crossVolumeOps() = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }), renameFile = { _, _ -> false })

    @Test
    fun aCrossVolumeMoveCopiesVerifiesAndRemovesTheSource() = runTest {
        val source = file("a/photo.jpg", "data")
        val dest = dir("b")

        val result = crossVolumeOps().paste(Clipboard(listOf(source.path), ClipboardMode.Cut), dest)

        assertEquals(1, result.done)
        assertTrue(result.failures.isEmpty())
        assertEquals("data", File(dest, "photo.jpg").readText())
        assertFalse(source.exists())
    }

    @Test
    fun aCrossVolumeMoveOfAFolderKeepsEverything() = runTest {
        file("album/one.txt", "1")
        file("album/sub/two.txt", "22")
        val dest = dir("out")

        val result = crossVolumeOps().paste(Clipboard(listOf(File(root, "album").path), ClipboardMode.Cut), dest)

        assertEquals(1, result.done)
        assertEquals("22", File(dest, "album/sub/two.txt").readText())
        assertFalse(File(root, "album").exists())
    }

    @Test
    fun aCrossVolumeMoveWithReplaceSendsTheOldFileToTheTrashAndMovesTheNewOne() = runTest {
        val source = file("a/photo.jpg", "new")
        val dest = dir("b")
        file("b/photo.jpg", "old")

        val result = crossVolumeOps().paste(
            Clipboard(listOf(source.path), ClipboardMode.Cut),
            dest,
            mapOf("photo.jpg" to ConflictChoice.Replace),
        )

        assertEquals("new", File(dest, "photo.jpg").readText())
        assertFalse(source.exists())
        assertEquals("old", File(trashDir, "${result.trashed.single().id}/photo.jpg").readText())
    }

    @Test
    fun aMoveCanSendEachItemToItsOwnFolderKeepingBothOnATakenName() = runTest {
        val book = file("Download/a.cbz", "new")
        val song = file("Download/b.mp3", "song")
        file("Comics/a.cbz", "old")
        val comics = File(root, "Comics")
        val music = File(root, "Music").apply { mkdirs() }

        val result = ops.paste(
            Clipboard(listOf(book.path, song.path), ClipboardMode.Cut), comics,
            into = mapOf(book.path to comics, song.path to music),
        )

        assertEquals(2, result.done)
        assertEquals("old", File(comics, "a.cbz").readText())
        assertEquals("new", File(comics, "a (1).cbz").readText())
        assertEquals("song", File(music, "b.mp3").readText())
        assertFalse(book.exists() || song.exists())
    }
}
