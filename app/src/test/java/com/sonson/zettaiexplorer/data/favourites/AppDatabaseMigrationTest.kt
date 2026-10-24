package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.sonson.zettaiexplorer.data.tags.TagStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Version 1 held only the favourites; the automatic migration 1 to 2 must add the tags without touching them. The file is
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
