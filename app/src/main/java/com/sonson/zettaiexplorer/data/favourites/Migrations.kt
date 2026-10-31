package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 7 replaced the audio player's folders by the folders of every section: the player's become the "Music" section's included
 * folders. Written by hand because the old table's rows are kept (an automatic migration would drop them).
 */
val Migration6To7 = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `section_folder` (`section` TEXT NOT NULL, `path` TEXT NOT NULL, `included` INTEGER NOT NULL, PRIMARY KEY(`section`, `path`))",
        )
        connection.execSQL("INSERT OR IGNORE INTO section_folder (section, path, included) SELECT 'Music', path, 1 FROM audio_folder")
        connection.execSQL("DROP TABLE audio_folder")
    }
}
