package com.sonson.zettaiexplorer.data.sections

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.domain.FolderChoice
import com.sonson.zettaiexplorer.domain.FolderSection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Real SQL on the host, like the exclusions. */
class SectionFolderStoreTest {
    private lateinit var database: AppDatabase
    private lateinit var store: SectionFolderStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        store = SectionFolderStore(database.sectionFolders())
    }

    @After
    fun tearDown() = database.close()

    private fun choice(section: FolderSection) = runBlocking { store.folders.first()[section] }

    @Test
    fun startsEmptyWhichMeansEverywhere() {
        assertEquals(FolderChoice(), choice(FolderSection.Gallery))
    }

    @Test
    fun eachSectionKeepsItsOwnIncludedAndExcludedFolders() = runBlocking {
        store.set(FolderSection.Gallery, "/s/DCIM", included = true)
        store.set(FolderSection.Gallery, "/s/DCIM/Cache", included = false)
        store.set(FolderSection.Images, "/s/Memes", included = false)

        assertEquals(FolderChoice(listOf("/s/DCIM"), listOf("/s/DCIM/Cache")), choice(FolderSection.Gallery))
        assertEquals(FolderChoice(emptyList(), listOf("/s/Memes")), choice(FolderSection.Images))
        assertEquals(FolderChoice(), choice(FolderSection.Videos))
    }

    @Test
    fun choosingAFolderInTheOtherListMovesIt() = runBlocking {
        store.set(FolderSection.Pdf, "/s/Docs", included = true)

        store.set(FolderSection.Pdf, "/s/Docs", included = false)

        assertEquals(FolderChoice(emptyList(), listOf("/s/Docs")), choice(FolderSection.Pdf))
    }

    @Test
    fun foldersComeBackSortedAndSettingTwiceKeepsOne() = runBlocking {
        store.set(FolderSection.Music, "/s/Music", true)
        store.set(FolderSection.Music, "/s/Audiobooks", true)
        store.set(FolderSection.Music, "/s/Music", true)

        assertEquals(listOf("/s/Audiobooks", "/s/Music"), choice(FolderSection.Music).included)
    }

    @Test
    fun removingAFolderLeavesTheOthersAndOtherSections() = runBlocking {
        store.set(FolderSection.Music, "/s/Music", true)
        store.set(FolderSection.Music, "/s/Podcasts", true)
        store.set(FolderSection.Audio, "/s/Music", true)

        store.remove(FolderSection.Music, "/s/Music")

        assertEquals(listOf("/s/Podcasts"), choice(FolderSection.Music).included)
        assertEquals(listOf("/s/Music"), choice(FolderSection.Audio).included)
    }

    @Test
    fun aMovedFolderTakesTheFoldersBelowItAlongInEverySectionButNotItsNeighbours() = runBlocking {
        store.set(FolderSection.Music, "/s/Music", true)
        store.set(FolderSection.Music, "/s/Music/Jazz", false)
        store.set(FolderSection.Audio, "/s/Music", true)
        store.set(FolderSection.Music, "/s/Music2", true)

        store.moved("/s/Music", "/s/Songs")

        assertEquals(FolderChoice(listOf("/s/Music2", "/s/Songs"), listOf("/s/Songs/Jazz")), choice(FolderSection.Music))
        assertEquals(listOf("/s/Songs"), choice(FolderSection.Audio).included)
    }
}
