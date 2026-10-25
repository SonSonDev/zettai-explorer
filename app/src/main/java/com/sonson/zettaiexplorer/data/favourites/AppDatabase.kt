package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.sonson.zettaiexplorer.data.backup.BackupDao
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderDao
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderEntity
import com.sonson.zettaiexplorer.data.rules.SortRuleDao
import com.sonson.zettaiexplorer.data.rules.SortRuleEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagDao
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity

/** Version 2 added the tags, 3 the sort rules, 4 the excluded folders: each a new table, so the automatic migrations only create it. */
@Database(
    entities = [FavouriteEntity::class, ItemTagEntity::class, SortRuleEntity::class, ExcludedFolderEntity::class],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favourites(): FavouriteDao
    abstract fun tags(): ItemTagDao
    abstract fun sortRules(): SortRuleDao
    abstract fun backup(): BackupDao
    abstract fun excluded(): ExcludedFolderDao
}
