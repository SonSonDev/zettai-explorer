package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.sonson.zettaiexplorer.data.tags.ItemTagDao
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity

/** Version 2 added the tags (a new table: the automatic migration 1 to 2 only creates it). */
@Database(
    entities = [FavouriteEntity::class, ItemTagEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favourites(): FavouriteDao
    abstract fun tags(): ItemTagDao
}
