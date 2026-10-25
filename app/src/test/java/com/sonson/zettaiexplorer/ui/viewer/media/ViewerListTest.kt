package com.sonson.zettaiexplorer.ui.viewer.media

import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.FileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerListTest {
    private fun entry(path: String) = FileEntry(path, path.substringAfterLast('/'), FileType.Video, 1, 1)

    @Test
    fun `a file that is in the list opens that list`() {
        val shown = listOf(entry("/a/clip.mp4"), entry("/a/clip (1).mp4"))

        assertEquals(shown, viewerList(shown, "/a/clip (1).mp4") { error("not needed") })
    }

    @Test
    fun `a file missing from the list opens alone, never the first one`() {
        val shown = listOf(entry("/a/clip.mp4"))

        val list = viewerList(shown, "/a/clip (1).mp4") { entry("/a/clip (1).mp4") }

        assertEquals(listOf("/a/clip (1).mp4"), list.map { it.path })
    }

    @Test
    fun `a file that is gone and missing gives nothing`() {
        assertTrue(viewerList(listOf(entry("/a/clip.mp4")), "/a/gone.mp4") { null }.isEmpty())
        assertTrue(viewerList(emptyList(), "/a/gone.mp4") { null }.isEmpty())
    }
}
