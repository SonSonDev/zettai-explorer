package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.sonson.zettaiexplorer.data.backup.BackupDao
import com.sonson.zettaiexplorer.data.rules.SortRuleDao
import com.sonson.zettaiexplorer.data.rules.SortRuleEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagDao
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity

/** Version 2 added the tags, version 3 the sort rules: each a new table, so the automatic migrations only create it. */
@Database(
    entities = [FavouriteEntity::class, ItemTagEntity::class, SortRuleEntity::class],
    version = 3,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favourites(): FavouriteDao
    abstract fun tags(): ItemTagDao
    abstract fun sortRules(): SortRuleDao
    abstract fun backup(): BackupDao
}
