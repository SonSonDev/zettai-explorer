package com.sonson.zettaiexplorer.data.favourites

import com.sonson.zettaiexplorer.data.tidy.TidyRuleStore
import com.sonson.zettaiexplorer.domain.TidyRule
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.domain.FolderChoice
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.comic.ComicProgressStore
import com.sonson.zettaiexplorer.domain.ComicProgress
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.favourites.Migration6To7
import com.sonson.zettaiexplorer.data.recents.RecentStore
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import kotlinx.coroutines.flow.first
import com.sonson.zettaiexplorer.data.comic.ComicCollectionStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Version 1 held only the favourites; the automatic migrations must add the tags (2) and the rules (3) without touching
 * what was there. The file is
 * built by hand from the exported schema `app/schemas/.../1.json` (the same statements, the same identity hash), then
 * opened by Room itself, which migrates and validates it. If the entities change without a new version and migration,
 * this test or the build fails. The helper from `room3-testing` was tried: its JVM build does not match the Android
 * runtime on the host classpath.
 */
class AppDatabaseMigrationTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val driver = BundledSQLiteDriver()

    /** The app's own way of opening the file, migrations included. */
    private fun open(file: File): AppDatabase =
        Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).addMigrations(Migration6To7).build()

    private fun versionOneFile(): File {
        val file = File(tmp.root, "zettai.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '64b803b98092e69120dea3a962b596bf')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("PRAGMA user_version = 1")
        }
        return file
    }

    /** The same, from the exported `2.json`: favourites and tags, identity hash of version 2. */
    private fun versionTwoFile(): File {
        val file = File(tmp.root, "zettai2.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'ae177755c6a6ea0d17d97ecf3f2bf918')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("INSERT INTO item_tag (path, name) VALUES ('/s/a.jpg', 'voyage')")
            db.execSQL("PRAGMA user_version = 2")
        }
        return file
    }

    /** The same, from the exported `3.json`: favourites, tags and rules, identity hash of version 3. */
    private fun versionThreeFile(): File {
        val file = File(tmp.root, "zettai3.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sort_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `query` TEXT NOT NULL, `type` TEXT, `scope` TEXT, `destination` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'd054d3d5a7bfd33a4f9859d7bd3f34eb')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("INSERT INTO item_tag (path, name) VALUES ('/s/a.jpg', 'voyage')")
            db.execSQL("INSERT INTO sort_rule (name, query, type, scope, destination) VALUES ('r', '#voyage', NULL, NULL, '/s/Trips')")
            db.execSQL("PRAGMA user_version = 3")
        }
        return file
    }

    /** The same, from the exported `4.json`: favourites, tags, rules and excluded folders, identity hash of version 4. */
    private fun versionFourFile(): File {
        val file = File(tmp.root, "zettai4.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sort_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `query` TEXT NOT NULL, `type` TEXT, `scope` TEXT, `destination` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `excluded_folder` (`path` TEXT NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '6822a3004420d47d82621723c7eacdee')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("INSERT INTO item_tag (path, name) VALUES ('/s/a.jpg', 'voyage')")
            db.execSQL("INSERT INTO sort_rule (name, query, type, scope, destination) VALUES ('r', '#voyage', NULL, NULL, '/s/Trips')")
            db.execSQL("INSERT INTO excluded_folder (path) VALUES ('/s/Cache')")
            db.execSQL("PRAGMA user_version = 4")
        }
        return file
    }

    /** The same, from the exported `5.json`: everything of version 4 plus the collections, identity hash of version 5. */
    private fun versionFiveFile(): File {
        val file = File(tmp.root, "zettai5.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sort_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `query` TEXT NOT NULL, `type` TEXT, `scope` TEXT, `destination` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `excluded_folder` (`path` TEXT NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `gallery_collection` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `collection_folder` (`collectionId` INTEGER NOT NULL, `path` TEXT NOT NULL, PRIMARY KEY(`collectionId`, `path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '83520579dfff3dc89263c80e18ed1ff1')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("INSERT INTO excluded_folder (path) VALUES ('/s/Cache')")
            db.execSQL("INSERT INTO gallery_collection (name) VALUES ('Screenshots')")
            db.execSQL("INSERT INTO collection_folder (collectionId, path) VALUES (1, '/s/DCIM/Screenshots')")
            db.execSQL("PRAGMA user_version = 5")
        }
        return file
    }

    /** The same, from the exported `6.json`: everything of version 5 plus the audio player's folders, identity hash of version 6. */
    private fun versionSixFile(): File {
        val file = File(tmp.root, "zettai6.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sort_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `query` TEXT NOT NULL, `type` TEXT, `scope` TEXT, `destination` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `excluded_folder` (`path` TEXT NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `gallery_collection` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `collection_folder` (`collectionId` INTEGER NOT NULL, `path` TEXT NOT NULL, PRIMARY KEY(`collectionId`, `path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `audio_folder` (`path` TEXT NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '7b8fad8bdc74e85ceec9f80be532ecc5')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("INSERT INTO excluded_folder (path) VALUES ('/s/Cache')")
            db.execSQL("INSERT INTO audio_folder (path) VALUES ('/s/Music')")
            db.execSQL("INSERT INTO audio_folder (path) VALUES ('/s/Podcasts')")
            db.execSQL("PRAGMA user_version = 6")
        }
        return file
    }

    @Test
    fun migratingFromVersionSixKeepsEverythingAndTurnsThePlayerFoldersIntoTheMusicSectionsIncludedFolders() = runBlocking {
        val database = open(versionSixFile())
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(listOf("/s/Cache"), ExclusionStore(database.excluded()).paths.first())

            val sections = SectionFolderStore(database.sectionFolders())
            val folders = sections.folders.first()
            assertEquals(FolderChoice(listOf("/s/Music", "/s/Podcasts"), emptyList()), folders[FolderSection.Music])
            assertEquals(FolderChoice(), folders[FolderSection.Audio]) // the others start empty
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionFiveKeepsEverythingAndEndsWithTheSectionFolders() = runBlocking {
        val file = versionFiveFile()
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(listOf("/s/Cache"), ExclusionStore(database.excluded()).paths.first())
            assertEquals(
                listOf("Screenshots" to listOf("/s/DCIM/Screenshots")),
                CollectionStore(database.collections()).collections.first().map { it.name to it.folders },
            )

            val sections = SectionFolderStore(database.sectionFolders())
            assertEquals(FolderChoice(), sections.folders.first()[FolderSection.Music]) // version 6 had no player folders: everywhere
            sections.set(FolderSection.Music, "/s/Music", included = true) // and the table works
            assertEquals(listOf("/s/Music"), sections.folders.first()[FolderSection.Music].included)
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionFourKeepsEverythingAndCreatesTheCollections() = runBlocking {
        val file = versionFourFile()
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(mapOf("/s/a.jpg" to listOf("voyage")), TagStore(database.tags()).tagsByPath.first())
            assertEquals(listOf("r"), RuleStore(database.sortRules()).rules.first().map { it.name })
            assertEquals(listOf("/s/Cache"), ExclusionStore(database.excluded()).paths.first())

            val collections = CollectionStore(database.collections())
            collections.createOrAdd("Screenshots", listOf("/s/DCIM/Screenshots")) // the new tables work
            assertEquals(
                listOf("Screenshots" to listOf("/s/DCIM/Screenshots")),
                collections.collections.first().map { it.name to it.folders },
            )
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionThreeKeepsEverythingAndCreatesTheExcludedFolders() = runBlocking {
        val file = versionThreeFile()
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(mapOf("/s/a.jpg" to listOf("voyage")), TagStore(database.tags()).tagsByPath.first())
            assertEquals(listOf("r"), RuleStore(database.sortRules()).rules.first().map { it.name })

            val exclusions = ExclusionStore(database.excluded())
            exclusions.add("/s/Cache") // the new table works
            assertEquals(listOf("/s/Cache"), exclusions.paths.first())
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionTwoKeepsFavouritesAndTagsAndCreatesTheRules() = runBlocking {
        val file = versionTwoFile()
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(mapOf("/s/a.jpg" to listOf("voyage")), TagStore(database.tags()).tagsByPath.first())

            val rules = RuleStore(database.sortRules())
            rules.add(SortRule(name = "r", query = "#voyage", type = null, scope = null, destination = "/s/Trips"))
            assertEquals(listOf("r"), rules.rules.first().map { it.name }) // the new table works
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionOneKeepsTheFavouritesAndCreatesTheTags() = runBlocking {
        val file = versionOneFile()
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(42L, database.favourites().all().single().addedAt)

            val tags = TagStore(database.tags())
            tags.add(listOf("/s/a.jpg"), "voyage") // the new table works
            assertEquals(mapOf("/s/a.jpg" to listOf("voyage")), tags.tagsByPath.first())
        } finally {
            database.close()
        }
    }

    /** A file of version [version], built from the statements of its exported schema. */
    private fun fileFromSchema(version: Int): File {
        val schema = Json.parseToJsonElement(File("schemas/com.sonson.zettaiexplorer.data.favourites.AppDatabase/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        val file = File(tmp.root, "zettai$version-schema.db")
        driver.open(file.path).use { db ->
            for (entity in schema.getValue("entities").jsonArray) {
                val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
                db.execSQL(entity.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
            }
            for (query in schema.getValue("setupQueries").jsonArray) db.execSQL(query.jsonPrimitive.content)
            db.execSQL("PRAGMA user_version = $version")
        }
        return file
    }

    @Test
    fun migratingFromVersionSevenKeepsTheTagsAndCreatesTheComicProgress() = runBlocking {
        val file = fileFromSchema(7)
        driver.open(file.path).use { it.execSQL("INSERT INTO item_tag (path, name) VALUES ('/s/a.cbz', 'artist:x')") }
        val database = open(file)
        try {
            assertEquals(mapOf("/s/a.cbz" to listOf("artist:x")), TagStore(database.tags()).tagsByPath.first())
            val comics = ComicProgressStore(database.comicProgress())
            comics.put("/s/a.cbz", ComicProgress(1, 3, false, 5)) // the new table works
            assertEquals(1, comics.get("/s/a.cbz")?.page)
        } finally {
            database.close()
        }
    }

    /** The same, from the exported `8.json`. */
    private fun versionEightFile(): File {
        val file = File(tmp.root, "zettai8.db")
        driver.open(file.path).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS `favourite` (`path` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `item_tag` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`path`, `name`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `sort_rule` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `query` TEXT NOT NULL, `type` TEXT, `scope` TEXT, `destination` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `excluded_folder` (`path` TEXT NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `gallery_collection` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `collection_folder` (`collectionId` INTEGER NOT NULL, `path` TEXT NOT NULL, PRIMARY KEY(`collectionId`, `path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `section_folder` (`section` TEXT NOT NULL, `path` TEXT NOT NULL, `included` INTEGER NOT NULL, PRIMARY KEY(`section`, `path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `comic_progress` (`path` TEXT NOT NULL, `page` INTEGER NOT NULL, `pageCount` INTEGER NOT NULL, `finished` INTEGER NOT NULL, `readAt` INTEGER NOT NULL, PRIMARY KEY(`path`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'ac7c35917f032b329098b2e6dfcc623e')")
            db.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)")
            db.execSQL("PRAGMA user_version = 8")
        }
        return file
    }

    @Test
    fun migratingFromVersionEightKeepsEverythingAndCreatesTheTidyLines() = runBlocking {
        val database = open(versionEightFile())
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            val tidy = TidyRuleStore(database.tidyRules())
            assertEquals(emptyList<TidyRule>(), tidy.rules.first())
            tidy.save(TidyRule(0, listOf("mp3", "flac"), "/s/Download", "/s/Music"))
            // A renamed folder is followed, as a source and as a destination; one that only starts alike is not.
            tidy.moved("/s/Music", "/s/Songs")
            tidy.moved("/s/Down", "/s/Other")
            assertEquals(listOf(TidyRule(1, listOf("mp3", "flac"), "/s/Download", "/s/Songs")), tidy.rules.first())
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionNineKeepsEverythingAndCreatesTheRecents() = runBlocking {
        val file = fileFromSchema(9)
        driver.open(file.path).use { it.execSQL("INSERT INTO favourite (path, addedAt) VALUES ('/s/a.jpg', 42)") }
        val database = open(file)
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            val recents = RecentStore(database.recents())
            assertEquals(emptyList<String>(), recents.all.first().map { it.path })
            recents.record("/s/a.jpg") // the new table works
            assertEquals(listOf("/s/a.jpg"), recents.all.first().map { it.path })
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionElevenKeepsTheCollectionsInTheAutomaticOrder() = runBlocking {
        val file = fileFromSchema(11)
        driver.open(file.path).use { db ->
            db.execSQL("INSERT INTO comic_collection (id, name, parentId) VALUES (1, 'GUNNM', NULL)")
            db.execSQL("INSERT INTO comic_collection_item (collectionId, path) VALUES (1, '/c/a.cbz')")
        }
        val database = open(file)
        try {
            val store = ComicCollectionStore(database.comicCollections())
            val all = store.collections.first()
            assertEquals(listOf("GUNNM"), all.map { it.name })
            assertEquals(listOf("/c/a.cbz"), all.single().comics)
            assertEquals(null, all.single().position)
            assertEquals(false, all.single().comicsOrdered)
            store.setOrder(listOf(1L)) // the new column works
            assertEquals(0, store.collections.first().single().position)
        } finally {
            database.close()
        }
    }
}
