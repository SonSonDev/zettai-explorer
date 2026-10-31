package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.PatchValue
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.SongTagsPatch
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

class SongTagBatchTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var root: File
    private lateinit var editor: FakeTagEditor
    private lateinit var ops: FileOperations
    private lateinit var batch: SongTagBatch
    private val rescanned = mutableListOf<String>()

    @Before
    fun setUp() {
        root = tmp.newFolder("storage")
        editor = FakeTagEditor()
        ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }))
        batch = SongTagBatch(SongTagUpdater(Dispatchers.Unconfined, editor, ops) { rescanned += it })
    }

    private fun song(name: String, tags: SongTags, cover: ByteArray? = null): String {
        val token = "orig-$name"
        editor.held[token] = tags
        cover?.let { editor.covers[token] = it }
        return File(root, "music/$name").apply { parentFile!!.mkdirs(); writeText(token) }.path
    }

    private suspend fun readOf(path: String) = editor.read(File(path)) as SongTagRead.Read

    @Test
    fun theAlbumIsSetOnEverySongWhileTheirOwnTitlesStay() = runTest {
        val one = song("1.mp3", SongTags(title = "Un", album = "X", track = 1))
        val two = song("2.mp3", SongTags(title = "Deux", album = "Y", track = 2))
        val loaded = batch.load(listOf(one, two))
        val report = batch.apply(loaded.songs, SongTagsPatch(album = PatchValue.To("Disque")), CoverEdit.Keep)

        assertEquals(listOf(one, two), report.saved)
        assertTrue(report.failures.isEmpty())
        assertEquals(SongTags(title = "Un", album = "Disque", track = 1), readOf(one).tags)
        assertEquals(SongTags(title = "Deux", album = "Disque", track = 2), readOf(two).tags)
        assertEquals(2, ops.listTrash().size)
        assertEquals(listOf(one, two), rescanned)
    }

    @Test
    fun aCoverIsGivenToEverySong() = runTest {
        val picture = byteArrayOf(9, 8, 7)
        val one = song("1.mp3", SongTags(title = "Un"))
        val two = song("2.mp3", SongTags(title = "Deux"))
        val loaded = batch.load(listOf(one, two))
        batch.apply(loaded.songs, SongTagsPatch(), CoverEdit.Replace(picture))
        for (path in listOf(one, two)) assertTrue(picture.contentEquals(readOf(path).cover))
    }

    @Test
    fun aSongThatFailsDoesNotStopTheOthersAndIsReported() = runTest {
        val good = song("1.mp3", SongTags(title = "Un"))
        val bad = song("2.mp3", SongTags(title = "Deux"))
        val also = song("3.mp3", SongTags(title = "Trois"))
        val loaded = batch.load(listOf(good, bad, also))
        editor.failOn = { it.name.startsWith(".2.") }
        val report = batch.apply(loaded.songs, SongTagsPatch(genre = PatchValue.To("Jazz")), CoverEdit.Keep)

        assertEquals(listOf(good, also), report.saved)
        assertEquals(1, report.failures.size)
        assertEquals(bad, report.failures.single().path)
        assertEquals("orig-2.mp3", File(bad).readText())
        assertEquals("Jazz", readOf(also).tags.genre)
    }

    @Test
    fun stoppingBetweenSongsKeepsWhatWasDoneAndSaysSo() = runTest {
        val paths = (1..4).map { song("$it.mp3", SongTags(title = "T$it")) }
        val loaded = batch.load(paths)
        var asked = 0
        val report = batch.apply(loaded.songs, SongTagsPatch(album = PatchValue.To("A")), CoverEdit.Keep, stop = { ++asked > 2 })

        assertTrue(report.stopped)
        assertEquals(paths.take(2), report.saved)
        assertEquals("A", readOf(paths[1]).tags.album)
        assertEquals("", readOf(paths[2]).tags.album)
    }

    @Test
    fun unreadableSongsAreLeftOutAndNamed() = runTest {
        val ok = song("1.mp3", SongTags(title = "Un"))
        val notAudio = File(root, "music/notes.txt").apply { parentFile!!.mkdirs(); writeText("x") }.path
        val gone = File(root, "music/gone.mp3").path
        val loaded = batch.load(listOf(ok, notAudio, gone))
        assertEquals(listOf(ok), loaded.songs.keys.toList())
        assertEquals(
            listOf(BatchFailure(notAudio, SongTagFailure.Unsupported), BatchFailure(gone, SongTagFailure.Missing)),
            loaded.unreadable,
        )
    }

    @Test
    fun theSharedCoverIsFoundAndDifferingOnesAreFlagged() = runTest {
        val pic = byteArrayOf(1, 2)
        val a = song("a.mp3", SongTags(), pic)
        val b = song("b.mp3", SongTags(), byteArrayOf(1, 2))
        val shared = batch.load(listOf(a, b))
        assertFalse(shared.coverMixed)
        assertTrue(pic.contentEquals(shared.cover))

        val c = song("c.mp3", SongTags(), byteArrayOf(3))
        val mixed = batch.load(listOf(a, c))
        assertTrue(mixed.coverMixed)
        assertEquals(null, mixed.cover)

        val none = song("d.mp3", SongTags())
        assertTrue(batch.load(listOf(a, none)).coverMixed)
        assertFalse(batch.load(listOf(none, song("e.mp3", SongTags()))).coverMixed)
    }

    @Test
    fun progressIsReportedForEverySong() = runTest {
        val paths = (1..3).map { song("$it.mp3", SongTags(title = "T$it")) }
        val loaded = batch.load(paths)
        val seen = mutableListOf<Int>()
        batch.apply(loaded.songs, SongTagsPatch(genre = PatchValue.To("G")), CoverEdit.Keep, onProgress = { done, total, _ -> seen += done * 10 + total })
        assertEquals(listOf(3, 13, 23, 33), seen)
    }
}
