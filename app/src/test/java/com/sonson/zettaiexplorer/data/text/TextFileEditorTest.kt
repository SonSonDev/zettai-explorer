package com.sonson.zettaiexplorer.data.text

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TextFileEditorTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun loaded(bytes: ByteArray) = (decodeEditable(bytes) as TextLoad.Loaded).doc

    @Test fun `crlf file is edited with lf and written back with crlf`() {
        val doc = loaded("a\r\nb\r\n".toByteArray())
        assertEquals("a\nb\n", doc.text)
        assertEquals(LineBreak.CrLf, doc.lineBreak)
        assertArrayEquals("a\r\nB\r\n".toByteArray(), encode("a\nB\n", doc))
    }

    @Test fun `old mac breaks are kept`() {
        val doc = loaded("a\rb".toByteArray())
        assertEquals(LineBreak.Cr, doc.lineBreak)
        assertArrayEquals("x\ry".toByteArray(), encode("x\ny", doc))
    }

    @Test fun `file without break uses lf`() {
        assertEquals(LineBreak.Lf, loaded("abc".toByteArray()).lineBreak)
    }

    @Test fun `utf8 stays utf8`() {
        val doc = loaded("été".toByteArray(Charsets.UTF_8))
        assertEquals(Charsets.UTF_8, doc.charset)
        assertArrayEquals("été!".toByteArray(Charsets.UTF_8), encode("été!", doc))
    }

    @Test fun `latin1 stays latin1 and refuses what it cannot hold`() {
        val doc = loaded("été".toByteArray(Charsets.ISO_8859_1))
        assertEquals(Charsets.ISO_8859_1, doc.charset)
        assertArrayEquals("é".toByteArray(Charsets.ISO_8859_1), encode("é", doc))
        assertNull(encode("日本", doc))
    }

    @Test fun `a zero byte means binary`() {
        assertTrue(decodeEditable(byteArrayOf(65, 0, 66)) is TextLoad.Binary)
    }

    @Test fun `a file over the preview limit is too big`() {
        val big = tmp.newFile("big.txt").apply { writeBytes(ByteArray((MaxPreviewBytes + 1).toInt()) { 65 }) }
        assertTrue(loadText(big) is TextLoad.TooBig)
    }

    @Test fun `a small file loads`() {
        val f = tmp.newFile("a.txt").apply { writeText("hi\n") }
        assertEquals("hi\n", (loadText(f) as TextLoad.Loaded).doc.text)
    }
}
