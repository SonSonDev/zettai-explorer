package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTest {
    @Test
    fun theDefaultLayoutHoldsEveryEntryGroupedBySection() {
        val layout = HomeLayout.Default
        assertEquals(HomeEntry.entries, layout.order)
        assertTrue(layout.hidden.isEmpty())
        assertEquals(listOf(HomeEntry.Gallery, HomeEntry.Music, HomeEntry.Comics, HomeEntry.Favourites, HomeEntry.Recents, HomeEntry.Tags), layout.entries(HomeSection.Libraries))
    }

    @Test
    fun anEntryMovesWithinItsOwnSectionOnly() {
        val moved = HomeLayout.Default.moved(HomeEntry.Favourites, 0)
        assertEquals(listOf(HomeEntry.Favourites, HomeEntry.Gallery, HomeEntry.Music, HomeEntry.Comics, HomeEntry.Recents, HomeEntry.Tags), moved.entries(HomeSection.Libraries))
        assertEquals(HomeLayout.Default.entries(HomeSection.FileTypes), moved.entries(HomeSection.FileTypes))
    }

    @Test
    fun aPanelListsTheShownLibrariesInTheUsersOrder() {
        val layout = HomeLayout.Default.moved(HomeEntry.Comics, 0).shown(HomeEntry.Music, false)
        assertEquals(listOf(HomeEntry.Comics, HomeEntry.Gallery), layout.libraries(HomeEntry.Gallery))
        // The library on screen keeps its place even when the home page hides it.
        assertEquals(listOf(HomeEntry.Comics, HomeEntry.Gallery, HomeEntry.Music), layout.libraries(HomeEntry.Music))
    }

    @Test
    fun aMoveBeyondTheSectionIsClamped() {
        val moved = HomeLayout.Default.moved(HomeEntry.Gallery, 99)
        assertEquals(listOf(HomeEntry.Music, HomeEntry.Comics, HomeEntry.Favourites, HomeEntry.Recents, HomeEntry.Tags, HomeEntry.Gallery), moved.entries(HomeSection.Libraries))
        assertEquals(moved.order, HomeLayout.Default.moved(HomeEntry.Gallery, 5).order)
    }

    @Test
    fun hidingAndShowingKeepsTheOrder() {
        val hidden = HomeLayout.Default.shown(HomeEntry.Music, false)
        assertEquals(listOf(HomeEntry.Gallery, HomeEntry.Comics, HomeEntry.Favourites, HomeEntry.Recents, HomeEntry.Tags), hidden.visible(HomeSection.Libraries))
        assertEquals(6, hidden.entries(HomeSection.Libraries).size)
        assertEquals(HomeLayout.Default, hidden.shown(HomeEntry.Music, true))
    }

    @Test
    fun visibleAllListsTheSectionsOneAfterTheOther() {
        val layout = HomeLayout.Default.shown(HomeEntry.Pdf, false).shown(HomeEntry.Trash, false)
        val all = layout.visibleAll()
        assertEquals(HomeEntry.entries - HomeEntry.Pdf - HomeEntry.Trash, all)
    }

    @Test
    fun whatIsWrittenIsReadBack() {
        val layout = HomeLayout.Default.moved(HomeEntry.Apk, 0).moved(HomeEntry.Trash, 0).shown(HomeEntry.Html, false)
        val (order, hidden) = layout.encode()
        assertEquals(layout, HomeLayout.decode(order, hidden))
    }

    @Test
    fun aMissingOrDamagedValueGivesTheDefault() {
        assertEquals(HomeLayout.Default, HomeLayout.decode(null, null))
        assertEquals(HomeLayout.Default, HomeLayout.decode("", ""))
        assertEquals(HomeLayout.Default, HomeLayout.decode("nope,,???", "x"))
    }

    @Test
    fun anUnknownNameIsSkippedAndARepeatedOneCountsOnce() {
        val layout = HomeLayout.decode("Music, Gone ,Music,Gallery", "Gone")
        assertEquals(listOf(HomeEntry.Music, HomeEntry.Gallery, HomeEntry.Comics, HomeEntry.Favourites, HomeEntry.Recents, HomeEntry.Tags), layout.entries(HomeSection.Libraries))
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun anEntryAVersionAddsLandsAtTheEndOfItsSection() {
        // An older file that knew only some of the entries.
        val layout = HomeLayout.decode("Images,Videos,Gallery", "")
        assertEquals(listOf(HomeEntry.Images, HomeEntry.Videos, HomeEntry.Audio, HomeEntry.Pdf, HomeEntry.Html, HomeEntry.Apk), layout.entries(HomeSection.FileTypes))
        assertEquals(HomeEntry.entries.toSet(), layout.order.toSet())
    }

    private fun files(vararg paths: String) = paths.map { IndexedFile(it, 100L) }

    @Test
    fun filesAreCountedByTypeWithTheExplorersRules() {
        val counts = countFileTypes(
            files(
                "/s/DCIM/a.jpg", "/s/DCIM/b.png", "/s/DCIM/anim.gif", "/s/Movies/c.mp4", "/s/Music/d.mp3", "/s/Docs/e.pdf",
                "/s/Docs/f.PDF", "/s/Web/g.html", "/s/Apps/h.apk", "/s/Docs/i.txt",
                "/s/.trash/1/j.jpg", "/s/DCIM/.hidden/k.jpg", "/s/Excluded/l.jpg", "/s/Excluded/sub/m.pdf", "/s/ExcludedNot/n.jpg",
            ),
            excluded = listOf("/s/Excluded"),
            downloadsDir = "/s/Download",
        )
        assertEquals(4, counts[HomeEntry.Images]) // a.jpg, b.png, anim.gif and the folder that merely starts with the same letters
        assertEquals(1, counts[HomeEntry.Videos])
        assertEquals(1, counts[HomeEntry.Audio])
        assertEquals(2, counts[HomeEntry.Pdf])
        assertEquals(1, counts[HomeEntry.Html])
        assertEquals(1, counts[HomeEntry.Apk])
        assertEquals(0, counts[HomeEntry.Downloads])
    }

    @Test
    fun eachTypeCountsOnlyWhereItsSectionReads() {
        val sections = SectionFolders(
            mapOf(
                FolderSection.Images to FolderChoice(included = listOf("/s/DCIM"), excluded = listOf("/s/DCIM/Cache")),
                FolderSection.Pdf to FolderChoice(excluded = listOf("/s/Docs/Old")),
            ),
        )
        val counts = countFileTypes(
            files("/s/DCIM/a.jpg", "/s/DCIM/Cache/b.jpg", "/s/Pictures/c.jpg", "/s/Docs/d.pdf", "/s/Docs/Old/e.pdf", "/s/Movies/f.mp4"),
            excluded = emptyList(),
            downloadsDir = null,
            sections = sections,
        )
        assertEquals(1, counts[HomeEntry.Images]) // only DCIM, without its Cache
        assertEquals(1, counts[HomeEntry.Pdf]) // the old folder is left out of the PDFs...
        assertEquals(1, counts[HomeEntry.Videos]) // ...and the other types are untouched
    }

    @Test
    fun theWeightOfEachTypeIsTheSumOfItsFiles() {
        val counts = countFileTypes(
            listOf(IndexedFile("/s/a.jpg", 1_000L), IndexedFile("/s/b.png", 2_500L), IndexedFile("/s/c.pdf", 40L), IndexedFile("/s/.hid/d.jpg", 9L)),
            excluded = emptyList(),
            downloadsDir = null,
        )
        assertEquals(3_500L, counts.bytesOf(HomeEntry.Images))
        assertEquals(40L, counts.bytesOf(HomeEntry.Pdf))
        assertEquals(0L, counts.bytesOf(HomeEntry.Videos))
        assertNull(counts.bytesOf(HomeEntry.Gallery))
    }

    @Test
    fun aNegativeSizeCountsAsNothing() {
        val counts = countFileTypes(listOf(IndexedFile("/s/a.jpg", -1L), IndexedFile("/s/b.jpg", 10L)), emptyList(), null)
        assertEquals(10L, counts.bytesOf(HomeEntry.Images))
    }

    @Test
    fun downloadsCountEveryFileUnderTheDownloadFolder() {
        val counts = countFileTypes(
            files("/s/Download/a.zip", "/s/Download/sub/b.pdf", "/s/DownloadX/c.zip", "/s/Download/.part/d.zip"),
            excluded = emptyList(),
            downloadsDir = "/s/Download/",
        )
        assertEquals(2, counts[HomeEntry.Downloads])
        assertEquals(200L, counts.bytesOf(HomeEntry.Downloads))
        assertEquals(1, counts[HomeEntry.Pdf]) // a file under Download is also a file of its type
    }

    @Test
    fun aTypeWithNoFileShowsZeroAndOtherEntriesShowNothing() {
        val counts = countFileTypes(emptyList(), emptyList(), null)
        assertEquals(0, counts[HomeEntry.Images])
        assertNull(counts[HomeEntry.Gallery])
        assertNull(counts[HomeEntry.Downloads])
    }

    @Test
    fun countsCanBeMerged() {
        val merged = HomeCounts(mapOf(HomeEntry.Images to 1)) + HomeCounts(mapOf(HomeEntry.Gallery to 5, HomeEntry.Images to 2), bytes = mapOf(HomeEntry.Gallery to 9L))
        assertEquals(2, merged[HomeEntry.Images])
        assertEquals(5, merged[HomeEntry.Gallery])
        assertEquals(9L, merged.bytesOf(HomeEntry.Gallery))
    }

    @Test
    fun theRoomOfAVolumeIsKeptByItsPath() {
        val counts = HomeCounts(spaces = mapOf("/s" to VolumeSpace(totalBytes = 100L, freeBytes = 25L)))
        assertEquals(0.75f, counts.spaceOf("/s")!!.usedFraction, 0.0001f)
        assertNull(counts.spaceOf("/other"))
        assertEquals(0f, VolumeSpace(0L, 0L).usedFraction, 0f)
        assertEquals(1f, VolumeSpace(10L, -5L).usedFraction, 0f)
    }

    @Test
    fun aDragLandsAsManyPlacesAwayAsTheFingerCovered() {
        assertEquals(2, dragTarget(startIndex = 0, offsetPx = 120f, rowPx = 56f, count = 5)) // 2.14 rows
        assertEquals(1, dragTarget(startIndex = 3, offsetPx = -100f, rowPx = 56f, count = 5)) // -1.8 rows
        assertEquals(3, dragTarget(startIndex = 3, offsetPx = 20f, rowPx = 56f, count = 5)) // a small move stays put
    }

    @Test
    fun aDragNeverLeavesTheList() {
        assertEquals(0, dragTarget(1, -1000f, 56f, 3))
        assertEquals(2, dragTarget(1, 1000f, 56f, 3))
        assertEquals(0, dragTarget(0, 5f, 56f, 0))
    }

    @Test
    fun anItemIsMovedInAList() {
        assertEquals(listOf("b", "c", "a"), listOf("a", "b", "c").movedTo(0, 2))
        assertEquals(listOf("c", "a", "b"), listOf("a", "b", "c").movedTo(2, 0))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").movedTo(1, 1))
        assertEquals(listOf("a", "b", "c"), listOf("a", "b", "c").movedTo(9, 0))
    }
}
