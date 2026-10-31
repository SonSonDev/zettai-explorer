package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The real library on small generated files: what it writes, it must read back, and the sound must stay byte for byte. */
class JaudiotaggerTagEditorTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val editor = JaudiotaggerTagEditor(Dispatchers.Unconfined)

    /** 20 silent MPEG-1 layer III frames (128 kbps, 44.1 kHz, 417 bytes each). */
    private fun mp3(name: String = "song.mp3"): File {
        val out = ByteArrayOutputStream()
        repeat(20) {
            out.write(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x04))
            out.write(ByteArray(413))
        }
        return tmp.newFile(name).apply { writeBytes(out.toByteArray()) }
    }

    /** A 0.1 s mono 8-bit PCM wave file. */
    private fun wav(name: String = "song.wav"): File {
        val data = ByteArray(800) { 128.toByte() }
        val buffer = ByteBuffer.allocate(44 + data.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray()).putInt(36 + data.size).put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(8000).putInt(8000).putShort(1).putShort(8)
        buffer.put("data".toByteArray()).putInt(data.size).put(data)
        return tmp.newFile(name).apply { writeBytes(buffer.array()) }
    }

    private val tags = SongTags(title = "Été", artist = "Les Amis", album = "Disque", albumArtist = "Collectif", track = 3, year = 2001, genre = "Jazz")

    private suspend fun roundTrip(file: File) {
        val before = (editor.read(file) as SongTagRead.Read).tags
        assertEquals(SongTagWrite.Done, editor.write(file, before, tags))
        assertEquals(tags, (editor.read(file) as SongTagRead.Read).tags)
    }

    @Test
    fun anMp3TakesAllTheFields() = runTest { roundTrip(mp3()) }

    @Test
    fun aWavTakesAllTheFields() = runTest { roundTrip(wav()) }

    @Test
    fun aFieldCanBeCleared() = runTest {
        val file = mp3()
        val before = (editor.read(file) as SongTagRead.Read).tags
        editor.write(file, before, tags)
        editor.write(file, tags, tags.copy(genre = "", year = null))
        assertEquals(tags.copy(genre = "", year = null), (editor.read(file) as SongTagRead.Read).tags)
    }

    @Test
    fun theSoundIsNotTouched() = runTest {
        val file = mp3()
        val frames = file.readBytes()
        editor.write(file, SongTags(), tags)
        val written = file.readBytes()
        assertArrayEquals(frames, written.copyOfRange(written.size - frames.size, written.size))
    }

    @Test
    fun aFileOfAnUnknownKindIsRefused() = runTest {
        val file = tmp.newFile("notes.txt").apply { writeText("hello") }
        assertEquals(SongTagRead.Failed(SongTagFailure.Unsupported), editor.read(file))
        assertEquals(SongTagWrite.Failed(SongTagFailure.Unsupported), editor.write(file, SongTags(), tags))
    }

    @Test
    fun aDamagedFileIsUnreadableNotACrash() = runTest {
        val file = tmp.newFile("broken.flac").apply { writeBytes(ByteArray(64) { 7 }) }
        assertEquals(SongTagRead.Failed(SongTagFailure.Unreadable), editor.read(file))
    }

    private val picture = ByteArray(300) { (it * 7).toByte() }

    private suspend fun coverOf(file: File) = (editor.read(file) as SongTagRead.Read).cover

    @Test
    fun aCoverIsWrittenAndReadBackByteForByte() = runTest {
        val file = mp3()
        assertNull(coverOf(file))
        assertEquals(SongTagWrite.Done, editor.write(file, SongTags(), SongTags(), CoverEdit.Replace(picture)))
        assertTrue(picture.contentEquals(coverOf(file)))
    }

    @Test
    fun aTagEditKeepsTheCoverAlreadyThere() = runTest {
        val file = mp3()
        editor.write(file, SongTags(), SongTags(), CoverEdit.Replace(picture))
        editor.write(file, SongTags(), tags)
        assertEquals(tags, (editor.read(file) as SongTagRead.Read).tags)
        assertTrue(picture.contentEquals(coverOf(file)))
    }

    @Test
    fun aNewCoverReplacesTheOldOneAndRemoveTakesItOut() = runTest {
        val file = mp3()
        val other = ByteArray(50) { 9 }
        editor.write(file, SongTags(), SongTags(), CoverEdit.Replace(picture))
        editor.write(file, SongTags(), SongTags(), CoverEdit.Replace(other))
        assertTrue(other.contentEquals(coverOf(file)))
        editor.write(file, SongTags(), SongTags(), CoverEdit.Remove)
        assertNull(coverOf(file))
    }
}
