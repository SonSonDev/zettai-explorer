package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.domain.FolderChoice
import com.sonson.zettaiexplorer.domain.FolderSection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The folders of each section travel with the export and the import, like the rest of the organisation data. */
class BackupSectionFoldersTest {
    private lateinit var database: AppDatabase
    private lateinit var backup: BackupStore
    private lateinit var sections: SectionFolderStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder { AppDatabase_Impl() }.setDriver(BundledSQLiteDriver()).build()
        backup = BackupStore(database.backup()) { 1_000L }
        sections = SectionFolderStore(database.sectionFolders())
    }

    @After
    fun tearDown() = database.close()

    private fun choice(section: FolderSection) = runBlocking { sections.folders.first()[section] }

    @Test
    fun theExportListsTheSectionFolders() = runBlocking {
        sections.set(FolderSection.Gallery, "/s/DCIM", true)

        val text = backup.export()

        assertTrue("\"sectionFolders\"" in text && "/s/DCIM" in text && "Gallery" in text)
    }

    @Test
    fun anExportComesBackThroughAnImportIntoAnEmptyApp() = runBlocking {
        sections.set(FolderSection.Gallery, "/s/DCIM", true)
        sections.set(FolderSection.Images, "/s/Memes", false)
        val text = backup.export()
        database.clearAllTables()

        val result = backup.import(text)

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, sectionFolders = 2), result)
        assertEquals(FolderChoice(listOf("/s/DCIM"), emptyList()), choice(FolderSection.Gallery))
        assertEquals(FolderChoice(emptyList(), listOf("/s/Memes")), choice(FolderSection.Images))
    }

    @Test
    fun theAudioFoldersOfAnOlderFileBecomeTheMusicSectionsIncludedFolders() = runBlocking {
        val result = backup.import("""{"version":1,"exportedAt":1,"audioFolders":["/s/Music","/s/Podcasts"]}""")

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0, sectionFolders = 2), result)
        assertEquals(listOf("/s/Music", "/s/Podcasts"), choice(FolderSection.Music).included)
    }

    @Test
    fun anOlderFileWithoutTheFieldImportsAndChangesNothing() = runBlocking {
        sections.set(FolderSection.Music, "/s/Music", true)

        val result = backup.import("""{"version":1,"exportedAt":1}""")

        assertEquals(ImportResult.Done(favourites = 0, tags = 0, rules = 0), result)
        assertEquals(listOf("/s/Music"), choice(FolderSection.Music).included)
    }

    @Test
    fun aBlankPathOrAnUnknownSectionMakesTheWholeFileInvalid() = runBlocking {
        val blank = backup.import("""{"version":1,"exportedAt":1,"sectionFolders":[{"section":"Music","path":" ","included":true}]}""")
        val unknown = backup.import("""{"version":1,"exportedAt":1,"sectionFolders":[{"section":"Nope","path":"/s/a","included":true}]}""")
        val blankOld = backup.import("""{"version":1,"exportedAt":1,"audioFolders":["/s/Music"," "]}""")

        assertEquals(listOf(ImportResult.Invalid, ImportResult.Invalid, ImportResult.Invalid), listOf(blank, unknown, blankOld))
        assertEquals(FolderChoice(), choice(FolderSection.Music))
    }
}
