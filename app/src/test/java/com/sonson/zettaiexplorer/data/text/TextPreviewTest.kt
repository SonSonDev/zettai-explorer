package com.sonson.zettaiexplorer.data.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TextPreviewTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun file(bytes: ByteArray) = File(tmp.root, "f.txt").apply { writeBytes(bytes) }

    private fun lines(preview: TextPreview) = preview as TextPreview.Lines

    @Test
    fun readsUtf8LinesWhateverTheLineEnding() {
        val result = lines(readTextPreview(file("été\r\nb\nc\rd\n".toByteArray())))

        assertEquals(listOf("été", "b", "c", "d"), result.lines)
        assertFalse(result.truncated)
        assertFalse(result.latin1)
    }

    @Test
    fun aFileThatIsNotUtf8IsReadAsLatin1() {
        val result = lines(readTextPreview(file(byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte()))))

        assertEquals(listOf("café"), result.lines)
        assertTrue(result.latin1)
    }

    @Test
    fun aFileWithAZeroByteIsBinary() {
        assertEquals(TextPreview.Binary, readTextPreview(file(byteArrayOf(0x41, 0x00, 0x42))))
    }

    @Test
    fun aFileLongerThanTheLimitIsCutAndSaysSo() {
        val result = lines(readTextPreview(file("abcdef\nghij".toByteArray()), maxBytes = 8))

        assertEquals(listOf("abcdef", "g"), result.lines)
        assertTrue(result.truncated)
        assertEquals(11L, result.totalBytes)
    }

    @Test
    fun aCharacterCutByTheLimitIsDroppedNotTurnedIntoLatin1() {
        // "é" is two bytes: a limit of 4 keeps "abc" and half of it.
        val result = lines(readTextPreview(file("abcéfg".toByteArray()), maxBytes = 4))

        assertEquals(listOf("abc"), result.lines)
        assertFalse(result.latin1)
        assertTrue(result.truncated)
    }

    @Test
    fun anEmptyFileHasNoLinesAndAVeryLongLineIsCutIntoPieces() {
        assertEquals(emptyList<String>(), lines(readTextPreview(file(ByteArray(0)))).lines)

        val long = "x".repeat(9000)
        assertEquals(listOf(4000, 4000, 1000), lines(readTextPreview(file(long.toByteArray()))).lines.map { it.length })
    }
}
