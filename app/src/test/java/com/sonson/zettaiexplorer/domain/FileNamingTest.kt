package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNamingTest {
    @Test
    fun freeNameIsKept() {
        assertEquals("photo.jpg", uniqueName("photo.jpg") { false })
    }

    @Test
    fun counterGoesBeforeTheExtension() {
        val taken = setOf("photo.jpg")
        assertEquals("photo (1).jpg", uniqueName("photo.jpg") { it in taken })
    }

    @Test
    fun counterSkipsTakenNumbers() {
        val taken = setOf("photo.jpg", "photo (1).jpg", "photo (2).jpg")
        assertEquals("photo (3).jpg", uniqueName("photo.jpg") { it in taken })
    }

    @Test
    fun folderWithoutExtensionGetsSuffix() {
        assertEquals("Pictures (1)", uniqueName("Pictures") { it == "Pictures" })
    }

    @Test
    fun leadingDotIsNotAnExtension() {
        assertEquals(".bashrc (1)", uniqueName(".bashrc") { it == ".bashrc" })
    }

    @Test
    fun onlyTheLastExtensionIsSplit() {
        assertEquals("archive.tar (1).gz", uniqueName("archive.tar.gz") { it == "archive.tar.gz" })
    }
}
