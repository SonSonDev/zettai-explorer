package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PathRulesTest {
    private val folders = setOf(File("/s/album"))

    private fun canPaste(destination: String, sources: List<String>, move: Boolean) =
        canPasteInto(File(destination), sources.map(::File), move) { it in folders }

    @Test
    fun movingIntoTheSameFolderIsPointless() {
        assertFalse(canPaste("/s/a", listOf("/s/a/x.txt", "/s/a/y.txt"), move = true))
        assertTrue(canPaste("/s/a", listOf("/s/a/x.txt"), move = false)) // copy = duplicate
        assertTrue(canPaste("/s/b", listOf("/s/a/x.txt"), move = true))
    }

    @Test
    fun movingIsPossibleAsSoonAsOneFileComesFromElsewhere() {
        assertTrue(canPaste("/s/a", listOf("/s/a/x.txt", "/s/b/y.txt"), move = true))
    }

    @Test
    fun aFolderCannotGoIntoItself() {
        assertFalse(canPaste("/s/album", listOf("/s/album"), move = false))
        assertFalse(canPaste("/s/album/sub", listOf("/s/album"), move = true))
        assertTrue(canPaste("/s/other", listOf("/s/album"), move = true))
    }

    @Test
    fun aSiblingWithTheSamePrefixIsNotInside() {
        assertTrue(canPaste("/s/album2", listOf("/s/album"), move = true))
    }

    @Test
    fun emptyClipboardCannotPaste() {
        assertFalse(canPaste("/s/a", emptyList(), move = false))
    }
}
