package com.sonson.zettaiexplorer.data.favourites

import com.sonson.zettaiexplorer.data.tidy.TidyRuleDao
import com.sonson.zettaiexplorer.data.tidy.TidyRuleEntity
import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.sonson.zettaiexplorer.data.backup.BackupDao
import com.sonson.zettaiexplorer.data.collections.CollectionDao
import com.sonson.zettaiexplorer.data.comic.ComicCollectionDao
import com.sonson.zettaiexplorer.data.comic.ComicCollectionEntity
import com.sonson.zettaiexplorer.data.comic.ComicCollectionItemEntity
import com.sonson.zettaiexplorer.data.comic.ComicProgressDao
import com.sonson.zettaiexplorer.data.comic.ComicProgressEntity
import com.sonson.zettaiexplorer.data.collections.CollectionEntity
import com.sonson.zettaiexplorer.data.collections.CollectionFolderEntity
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderDao
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderEntity
import com.sonson.zettaiexplorer.data.recents.RecentDao
import com.sonson.zettaiexplorer.data.recents.RecentEntity
import com.sonson.zettaiexplorer.data.rules.SortRuleDao
import com.sonson.zettaiexplorer.data.rules.SortRuleEntity
import com.sonson.zettaiexplorer.data.sections.SectionFolderDao
import com.sonson.zettaiexplorer.data.sections.SectionFolderEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagDao
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity

/** Version 2 added the tags, 3 the sort rules, 4 the excluded folders, 5 the Gallery collections (two tables), 6 the folders of the audio player: each only new tables, so the automatic migrations only create it. Version 7 swaps the player's folders for the folders of every section, by the hand-written [Migration6To7]; 8 added the comics' reading state, 9 the lines of the tidy page, 10 the files opened lately, 11 the comic collections (two tables). */
@Database(
    entities = [
        FavouriteEntity::class, ItemTagEntity::class, SortRuleEntity::class, ExcludedFolderEntity::class,
        CollectionEntity::class, CollectionFolderEntity::class, SectionFolderEntity::class, ComicProgressEntity::class, TidyRuleEntity::class, RecentEntity::class,
        ComicCollectionEntity::class, ComicCollectionItemEntity::class,
    ],
    version = 12,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 7, to = 8), AutoMigration(from = 8, to = 9), AutoMigration(from = 9, to = 10), AutoMigration(from = 10, to = 11), AutoMigration(from = 11, to = 12)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favourites(): FavouriteDao
    abstract fun tags(): ItemTagDao
    abstract fun sortRules(): SortRuleDao
    abstract fun backup(): BackupDao
    abstract fun excluded(): ExcludedFolderDao
    abstract fun collections(): CollectionDao
    abstract fun sectionFolders(): SectionFolderDao
    abstract fun comicProgress(): ComicProgressDao
    abstract fun tidyRules(): TidyRuleDao
    abstract fun recents(): RecentDao
    abstract fun comicCollections(): ComicCollectionDao
}
