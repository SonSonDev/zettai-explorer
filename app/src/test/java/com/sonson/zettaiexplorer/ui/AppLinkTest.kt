package com.sonson.zettaiexplorer.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLinkTest {
    @Test
    fun `every link comes back from the two strings it is written as`() {
        for (link in listOf(AppLink.Exports, AppLink.Player, AppLink.Ftp, AppLink.ManageTags, AppLink.Recents, AppLink.Comics, AppLink.Music, AppLink.Gallery, AppLink.OpenFile("/a/b.mp4"), AppLink.OpenFolder("/a"), AppLink.View("/a/page.html"))) {
            assertEquals(link, AppLink.from(link.target, link.argument))
        }
    }

    @Test
    fun `a normal launch or a half-written link is no link`() {
        assertNull(AppLink.from(null, null))
        assertNull(AppLink.from("unknown", "/a"))
        assertNull(AppLink.from("file", null))
        assertNull(AppLink.from("folder", "  "))
    }
}
