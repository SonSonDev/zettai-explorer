package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import com.sonson.zettaiexplorer.domain.SongTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

/** The whole safe save (copy, write, read back, swap) with the real library: the fake editor cannot catch what only the real one refuses. */
class SongTagUpdaterRealTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val editor = JaudiotaggerTagEditor(Dispatchers.Unconfined)

    private fun mp3(): File {
        val out = ByteArrayOutputStream()
        repeat(20) {
            out.write(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x04))
            out.write(ByteArray(413))
        }
        return File(tmp.newFolder("storage"), "music/01 Premier.mp3").apply { parentFile!!.mkdirs(); writeBytes(out.toByteArray()) }
    }

    @Test
    fun aRealMp3IsRetaggedAndTheOldOneIsInTheTrash() = runTest {
        val song = mp3()
        val root = song.parentFile!!.parentFile!!
        val ops = FileOperations(Dispatchers.Unconfined, VolumeTrash({ listOf(root) }))
        val updater = SongTagUpdater(Dispatchers.Unconfined, editor, ops) { }
        val before = (updater.load(song.path) as SongTagRead.Read).tags
        val after = SongTags(title = "Été", artist = "Les Amis", album = "Disque", albumArtist = "Collectif", track = 1, year = 2001, genre = "Rock")

        assertEquals(SongTagSave.Saved, updater.save(song.path, before, after))

        assertEquals(after, (updater.load(song.path) as SongTagRead.Read).tags)
        assertEquals(1, ops.listTrash().size)
        assertTrue(song.parentFile!!.list()!!.none { it.contains(".part") })
    }
}
