package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class HtmlServingTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun file(path: String, text: String = "x") = File(tmp.root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun site() = File(tmp.root, "site").apply { mkdirs() }

    @Test
    fun `a file of the folder and of its sub-folders is served`() {
        file("site/index.html")
        file("site/css/app.css")

        assertEquals(File(site(), "index.html").canonicalFile, servedFile(site(), "index.html"))
        assertEquals(File(site(), "css/app.css").canonicalFile, servedFile(site(), "/css/app.css"))
    }

    @Test
    fun `a path that climbs out of the folder is refused`() {
        file("site/index.html")
        file("secret.txt", "private")

        assertNull(servedFile(site(), "../secret.txt"))
        assertNull(servedFile(site(), "css/../../secret.txt"))
        assertNull(servedFile(site(), "/../secret.txt"))
        // A sibling folder whose name starts like the served folder is not inside it.
        file("site-other/a.txt")
        assertNull(servedFile(site(), "../site-other/a.txt"))
    }

    @Test
    fun `a missing file, a folder and an empty path are not served`() {
        file("site/css/app.css")

        assertNull(servedFile(site(), "nope.js"))
        assertNull(servedFile(site(), "css"))
        assertNull(servedFile(site(), ""))
        assertNull(servedFile(site(), "/"))
    }

    @Test
    fun `a symbolic link pointing out of the folder is refused`() {
        file("site/index.html")
        val outside = file("outside/secret.txt", "private")
        val link = File(site(), "link.txt")
        val made = try {
            Files.createSymbolicLink(link.toPath(), outside.toPath())
            true
        } catch (_: Exception) {
            false // creating links needs a privilege on Windows
        }
        assumeTrue(made)

        assertNull(servedFile(site(), "link.txt"))
    }

    @Test
    fun `resources get a content type by their extension`() {
        assertEquals("text/html", mimeTypeOfResource("Index.HTML"))
        assertEquals("text/javascript", mimeTypeOfResource("app.mjs"))
        assertEquals("image/svg+xml", mimeTypeOfResource("logo.svg"))
        assertEquals("font/woff2", mimeTypeOfResource("f.woff2"))
        assertEquals("application/octet-stream", mimeTypeOfResource("data.bin"))
        assertEquals("application/octet-stream", mimeTypeOfResource("noext"))
    }

    @Test
    fun `text resources are told from the others`() {
        assertTrue(isTextResource("text/html"))
        assertTrue(isTextResource("application/json"))
        assertTrue(isTextResource("image/svg+xml"))
        assertFalse(isTextResource("image/png"))
        assertFalse(isTextResource("application/octet-stream"))
    }

    @Test
    fun `well-formed UTF-8 is recognised, also when a character is cut by the end of the sample`() {
        val text = "Été à Paris ✓".toByteArray(Charsets.UTF_8)

        assertTrue(looksUtf8(text, text.size))
        assertTrue(looksUtf8(text, 1)) // "É" is two bytes: the first one alone is a cut, not an error
        assertTrue(looksUtf8("plain ascii".toByteArray(), 11))
    }

    @Test
    fun `bytes that are not UTF-8 are not taken for it`() {
        val latin1 = "Été".toByteArray(Charsets.ISO_8859_1)

        assertFalse(looksUtf8(latin1, latin1.size))
    }
}
