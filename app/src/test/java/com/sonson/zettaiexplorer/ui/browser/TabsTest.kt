package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.domain.TypeFilter
import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class TabsTest {
    private val start = File("/storage/emulated/0")
    private val base = BrowserState(dir = start, atRoot = true, root = start, home = true)

    @Test fun `a single tab shows no strip`() = assertFalse(base.hasTabs)

    @Test fun `a new tab opens at the home and keeps the first tab's view`() {
        val inFolder = base.copy(home = false, dir = File(start, "DCIM"), atRoot = false, clipboard = null)
        val two = inFolder.newTab(start)
        assertTrue(two.hasTabs)
        assertEquals(1, two.activeTab)
        assertTrue(two.home)
        assertEquals(File(start, "DCIM"), two.tabViews[0].dir)
        assertFalse(two.tabViews[0].home)
    }

    @Test fun `switching restores the other tab and drops the selection`() {
        val two = base.copy(home = false, dir = File(start, "DCIM"), atRoot = false).newTab(start)
        val back = two.copy(selection = setOf("/x")).selectTab(0)
        assertEquals(File(start, "DCIM"), back.dir)
        assertFalse(back.home)
        assertTrue(back.selection.isEmpty())
        assertTrue(back.tabViews[1].home)
    }

    @Test fun `the clipboard is shared by every tab`() {
        val clip = com.sonson.zettaiexplorer.data.files.Clipboard(listOf("/a"), com.sonson.zettaiexplorer.data.files.ClipboardMode.Cut)
        val two = base.copy(clipboard = clip).newTab(start)
        assertEquals(clip, two.selectTab(0).clipboard)
    }

    @Test fun `closing the active tab shows its neighbour and one tab is always left`() {
        val three = base.copy(typeFilter = TypeFilter.Images, home = false).newTab(start).newTab(start)
        val closed = three.closeTab(2)
        assertEquals(1, closed.activeTab)
        assertEquals(2, closed.tabs.size)
        val one = closed.closeTab(1)
        assertEquals(TypeFilter.Images, one.typeFilter)
        assertFalse(one.hasTabs)
        assertEquals(one, one.closeTab(0))
    }

    @Test fun `closing a tab before the active one keeps the active view`() {
        val three = base.newTab(start).newTab(start)
        val closed = three.closeTab(0)
        assertEquals(1, closed.activeTab)
        assertEquals(2, closed.tabs.size)
    }
}
