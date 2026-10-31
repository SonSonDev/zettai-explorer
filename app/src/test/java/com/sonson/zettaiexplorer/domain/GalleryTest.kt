package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class GalleryTest {
    private fun media(path: String, type: FileType = FileType.Image, taken: Long = 0L) =
        IndexedMedia(path, path.substringAfterLast('/'), type, 10L, taken)

    private fun entries(
        vararg items: IndexedMedia,
        filter: GalleryFilter = GalleryFilter.All,
        exclusions: Set<String> = emptySet(),
        scope: FolderScope = FolderScope.Unrestricted,
        exists: (String) -> Boolean = { true },
    ) = galleryEntries(items.toList(), filter, exclusions, scope, exists).map { it.path }

    @Test
    fun theGalleryReadsOnlyItsIncludedFoldersAndSkipsItsExcludedOnes() {
        val inCamera = media("/s/DCIM/Camera/a.jpg")
        val inCache = media("/s/DCIM/Cache/b.jpg")
        val elsewhere = media("/s/Pictures/c.jpg")
        val scope = FolderScope(included = listOf("/s/DCIM"), excluded = listOf("/s/DCIM/Cache"))

        assertEquals(listOf("/s/DCIM/Camera/a.jpg"), entries(inCamera, inCache, elsewhere, scope = scope))
    }

    @Test
    fun theNewestComesFirstAndTiesSortByName() {
        val result = entries(
            media("/s/b.jpg", taken = 100),
            media("/s/c.jpg", taken = 300),
            media("/s/A.jpg", taken = 100),
        )

        assertEquals(listOf("/s/c.jpg", "/s/A.jpg", "/s/b.jpg"), result)
    }

    @Test
    fun theFilterKeepsPhotosAndGifsOrVideos() {
        val all = arrayOf(media("/s/a.jpg"), media("/s/b.gif", FileType.Gif), media("/s/c.mp4", FileType.Video))

        assertEquals(listOf("/s/a.jpg", "/s/b.gif"), entries(*all, filter = GalleryFilter.Photos).sorted())
        assertEquals(listOf("/s/c.mp4"), entries(*all, filter = GalleryFilter.Videos))
        assertEquals(3, entries(*all).size)
    }

    @Test
    fun hiddenFilesAndFoldersAndTheTrashNeverShow() {
        val result = entries(
            media("/s/.hidden.jpg"),
            media("/s/.thumbnails/a.jpg"),
            media("/s/.trash/12/a.jpg"),
            media("/s/ok.jpg"),
        )

        assertEquals(listOf("/s/ok.jpg"), result)
    }

    @Test
    fun anExcludedFolderIsLeftOutWithEverythingBelowIt() {
        val result = entries(
            media("/s/DCIM/Cache/a.jpg"),
            media("/s/DCIM/Cache/deep/b.jpg"),
            media("/s/DCIM/CacheNot/c.jpg"),
            media("/s/DCIM/d.jpg"),
            exclusions = setOf("/s/DCIM/Cache"),
        )

        assertEquals(listOf("/s/DCIM/CacheNot/c.jpg", "/s/DCIM/d.jpg"), result.sorted())
    }

    @Test
    fun aFileThatIsGoneIsDropped() {
        val result = entries(media("/s/a.jpg"), media("/s/gone.jpg"), exists = { it != "/s/gone.jpg" })

        assertEquals(listOf("/s/a.jpg"), result)
    }

    @Test
    fun theAspectRatioOfAPictureTravelsToTheEntry() {
        val result = galleryEntries(
            listOf(IndexedMedia("/s/a.jpg", "a.jpg", FileType.Image, 1L, 0L, aspectRatio = 1.5f), media("/s/b.jpg", taken = -1)),
            GalleryFilter.All,
            emptySet(),
        ) { true }

        assertEquals(listOf(1.5f, 1f), result.map { it.aspectRatio })
    }

    @Test
    fun aPathListedTwiceAppearsOnce() {
        assertEquals(1, entries(media("/s/a.jpg"), media("/s/a.jpg")).size)
    }

    @Test
    fun hiddenPathsAreOnlyDotPrefixedSteps() {
        assertTrue(inHiddenPath("/storage/emulated/0/.trash/1/a.jpg"))
        assertFalse(inHiddenPath("/storage/emulated/0/DCIM/a.b.jpg"))
        assertFalse(inHiddenPath("/storage/emulated/0/DCIM/Camera/a.jpg"))
    }

    @Test
    fun daysAreCalendarDaysInTheGivenZone() {
        val utc = ZoneOffset.UTC
        val day1Late = LocalDate.of(2026, 10, 24).atTime(23, 30).toInstant(utc).toEpochMilli()
        val day1Early = LocalDate.of(2026, 10, 24).atTime(0, 10).toInstant(utc).toEpochMilli()
        val day2 = LocalDate.of(2026, 10, 25).atTime(9, 0).toInstant(utc).toEpochMilli()
        val sorted = galleryEntries(
            listOf(media("/s/a.jpg", taken = day1Early), media("/s/b.jpg", taken = day2), media("/s/c.jpg", taken = day1Late)),
            GalleryFilter.All,
            emptySet(),
        ) { true }

        val groups = groupByDay(sorted, utc)

        assertEquals(listOf(LocalDate.of(2026, 10, 25), LocalDate.of(2026, 10, 24)), groups.map { it.day })
        assertEquals(listOf("/s/b.jpg"), groups[0].entries.map { it.path })
        assertEquals(listOf("/s/c.jpg", "/s/a.jpg"), groups[1].entries.map { it.path })
    }

    @Test
    fun theSameInstantFallsOnDifferentDaysInDifferentZones() {
        val instant = LocalDate.of(2026, 10, 24).atTime(23, 30).toInstant(ZoneOffset.UTC).toEpochMilli()
        val one = galleryEntries(listOf(media("/s/a.jpg", taken = instant)), GalleryFilter.All, emptySet()) { true }

        assertEquals(LocalDate.of(2026, 10, 24), groupByDay(one, ZoneOffset.UTC).single().day)
        assertEquals(LocalDate.of(2026, 10, 25), groupByDay(one, ZoneId.of("Asia/Tokyo")).single().day)
    }

    @Test
    fun noEntriesMakeNoGroups() {
        assertTrue(groupByDay(emptyList(), ZoneOffset.UTC).isEmpty())
    }
}

class GalleryRefineTest {
    private fun entry(path: String) = FileEntry(path, path.substringAfterLast('/'), FileType.Image, 1L, 0L)

    private val all = listOf(entry("/s/a.jpg"), entry("/s/b.jpg"), entry("/s/c.jpg"))
    private val tags = mapOf("/s/a.jpg" to listOf("Été"), "/s/b.jpg" to listOf("plage", "ete"))

    @Test
    fun withoutAnyFilterNothingIsRemoved() {
        assertEquals(all, refineGallery(all, emptySet(), tags, favouritesOnly = false, tag = null))
    }

    @Test
    fun favouritesOnlyKeepsTheStarsInOrder() {
        val result = refineGallery(all, setOf("/s/c.jpg", "/s/a.jpg"), tags, favouritesOnly = true, tag = null)

        assertEquals(listOf("/s/a.jpg", "/s/c.jpg"), result.map { it.path })
    }

    @Test
    fun aTagMatchesIgnoringCaseAndAccents() {
        val result = refineGallery(all, emptySet(), tags, favouritesOnly = false, tag = "ETE")

        assertEquals(listOf("/s/a.jpg", "/s/b.jpg"), result.map { it.path })
    }

    @Test
    fun aTagAndTheStarsMustBothHold() {
        val result = refineGallery(all, setOf("/s/b.jpg"), tags, favouritesOnly = true, tag = "ete")

        assertEquals(listOf("/s/b.jpg"), result.map { it.path })
    }
}

class GalleryFoldersTest {
    private fun entry(path: String, taken: Long) = FileEntry(path, path.substringAfterLast('/'), FileType.Image, 1L, taken)

    @Test
    fun theFolderOfAPathIsItsParentWithSlashes() {
        assertEquals("/s/DCIM/Camera", folderOf("/s/DCIM/Camera/a.jpg"))
        assertEquals("", folderOf("a.jpg"))
    }

    @Test
    fun mediaAreGroupedByTheFolderTheyAreDirectlyIn() {
        val folders = galleryFolders(
            listOf(entry("/s/DCIM/a.jpg", 1), entry("/s/DCIM/b.jpg", 2), entry("/s/DCIM/Camera/c.jpg", 3)),
        )

        assertEquals(mapOf("/s/DCIM" to 2, "/s/DCIM/Camera" to 1), folders.associate { it.path to it.count })
    }

    @Test
    fun theCoverIsTheNewestItemAndTheFoldersAreNewestFirst() {
        val folders = galleryFolders(
            listOf(entry("/s/Old/a.jpg", 5), entry("/s/New/a.jpg", 10), entry("/s/New/b.jpg", 30), entry("/s/Old/b.jpg", 20)),
        )

        assertEquals(listOf("/s/New", "/s/Old"), folders.map { it.path })
        assertEquals("/s/New/b.jpg", folders[0].cover.path)
        assertEquals("/s/Old/b.jpg", folders[1].cover.path)
    }

    @Test
    fun twoFoldersWithTheSameNameCanBeToldApartByTheirParent() {
        val folders = galleryFolders(listOf(entry("/s/DCIM/Screenshots/a.jpg", 2), entry("/s/RetroArch/Screenshots/b.jpg", 1)))

        assertEquals(listOf("Screenshots", "Screenshots"), folders.map { it.name })
        assertEquals(listOf("DCIM", "RetroArch"), folders.map { it.parentName })
    }

    @Test
    fun foldersOfTheSameAgeSortByNameIgnoringCase() {
        val folders = galleryFolders(listOf(entry("/s/b/x.jpg", 1), entry("/s/A/x.jpg", 1)))

        assertEquals(listOf("A", "b"), folders.map { it.name })
    }

    @Test
    fun noMediaMakeNoFolders() {
        assertEquals(emptyList<GalleryFolder>(), galleryFolders(emptyList()))
    }
}
