package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.sonson.zettaiexplorer.data.audio.AudioFolderStore
import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.rules.RuleStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.SortRule
import kotlinx.coroutines.flow.first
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

    @Test
    fun migratingFromVersionFiveKeepsEverythingAndCreatesTheAudioFolders() = runBlocking {
        val file = versionFiveFile()
        val database = Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).build()
        try {
            assertEquals(listOf("/s/a.jpg"), database.favourites().all().map { it.path })
            assertEquals(listOf("/s/Cache"), ExclusionStore(database.excluded()).paths.first())
            assertEquals(
                listOf("Screenshots" to listOf("/s/DCIM/Screenshots")),
                CollectionStore(database.collections()).collections.first().map { it.name to it.folders },
            )

            val audio = AudioFolderStore(database.audioFolders())
            assertEquals(emptyList<String>(), audio.paths.first()) // the new table starts empty: the player reads everything
            audio.add("/s/Music") // and works
            assertEquals(listOf("/s/Music"), audio.paths.first())
        } finally {
            database.close()
        }
    }

    @Test
    fun migratingFromVersionFourKeepsEverythingAndCreatesTheCollections() = runBlocking {
        val file = versionFourFile()
        val database = Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).build()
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
        val database = Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).build()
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
        val database = Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).build()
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
        val database = Room.databaseBuilder<AppDatabase>(file.path) { AppDatabase_Impl() }.setDriver(driver).build()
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
}
