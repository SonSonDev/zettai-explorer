package com.sonson.zettaiexplorer.data.backup

import com.sonson.zettaiexplorer.data.tidy.TidyRuleEntity
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.sonson.zettaiexplorer.data.sections.SectionFolderEntity
import com.sonson.zettaiexplorer.data.collections.CollectionEntity
import com.sonson.zettaiexplorer.data.comic.ComicCollectionEntity
import com.sonson.zettaiexplorer.data.comic.ComicCollectionItemEntity
import com.sonson.zettaiexplorer.data.comic.ComicProgressEntity
import com.sonson.zettaiexplorer.data.collections.CollectionFolderEntity
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderEntity
import com.sonson.zettaiexplorer.domain.cleanCollectionName
import com.sonson.zettaiexplorer.domain.sameCollectionName
import com.sonson.zettaiexplorer.data.favourites.FavouriteEntity
import com.sonson.zettaiexplorer.data.rules.SortRuleEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity

/** Reads every table for an export, and merges an import into all of them in one transaction. */
@Dao
abstract class BackupDao {
    @Query("SELECT * FROM favourite ORDER BY addedAt, path")
    abstract suspend fun favourites(): List<FavouriteEntity>

    @Query("SELECT * FROM item_tag ORDER BY path, name")
    abstract suspend fun tags(): List<ItemTagEntity>

    @Query("SELECT * FROM sort_rule ORDER BY id")
    abstract suspend fun rules(): List<SortRuleEntity>

    @Query("SELECT * FROM excluded_folder ORDER BY path")
    abstract suspend fun excluded(): List<ExcludedFolderEntity>

    @Query("SELECT * FROM section_folder ORDER BY section, path")
    abstract suspend fun sectionFolders(): List<SectionFolderEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertSectionFolders(rows: List<SectionFolderEntity>)

    @Query("SELECT * FROM comic_progress ORDER BY path")
    abstract suspend fun comics(): List<ComicProgressEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertComics(rows: List<ComicProgressEntity>)

    @Query("SELECT * FROM tidy_rule ORDER BY id")
    abstract suspend fun tidyRules(): List<TidyRuleEntity>

    @Insert
    abstract suspend fun insertTidyRules(rows: List<TidyRuleEntity>)

    @Query("SELECT * FROM gallery_collection ORDER BY id")
    abstract suspend fun collectionRows(): List<CollectionEntity>

    @Query("SELECT * FROM collection_folder ORDER BY collectionId, path")
    abstract suspend fun collectionFolderRows(): List<CollectionFolderEntity>

    @Query("SELECT * FROM comic_collection ORDER BY id")
    abstract suspend fun comicCollectionRows(): List<ComicCollectionEntity>

    @Query("SELECT * FROM comic_collection_item ORDER BY collectionId, path")
    abstract suspend fun comicCollectionItemRows(): List<ComicCollectionItemEntity>

    @Insert
    abstract suspend fun insertComicCollection(row: ComicCollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertComicCollectionItems(rows: List<ComicCollectionItemEntity>)

    @Insert
    abstract suspend fun insertCollection(row: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertCollectionFolders(rows: List<CollectionFolderEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertExcluded(rows: List<ExcludedFolderEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertFavourites(rows: List<FavouriteEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertTags(rows: List<ItemTagEntity>)

    @Insert
    abstract suspend fun insertRules(rows: List<SortRuleEntity>)

    /**
     * Adds what is missing and deletes nothing. Either everything is written or nothing is (one transaction). Returns how
     * many favourites, tags, rules and excluded folders were new. A rule already present with the same fields is not added again.
     */
    @Transaction
    open suspend fun merge(
        favourites: List<FavouriteEntity>,
        tags: List<ItemTagEntity>,
        rules: List<SortRuleEntity>,
        excluded: List<ExcludedFolderEntity> = emptyList(),
        collections: List<BackupCollection> = emptyList(),
        sectionFolders: List<SectionFolderEntity> = emptyList(),
        comics: List<ComicProgressEntity> = emptyList(),
        tidyRules: List<TidyRuleEntity> = emptyList(),
        comicCollections: List<BackupComicCollection> = emptyList(),
    ): ImportResult.Done {
        val before = Triple(favourites().size, tags().size, rules().size)
        val excludedBefore = excluded().size
        val sectionsBefore = sectionFolders().size
        insertFavourites(favourites)
        insertTags(tags)
        insertExcluded(excluded)
        insertSectionFolders(sectionFolders)
        val known = rules().map { it.copy(id = 0) }.toHashSet()
        insertRules(rules.map { it.copy(id = 0) }.filter { known.add(it) })
        val comicsBefore = comics().size
        insertComics(comics)
        val created = mergeCollections(collections)
        val comicCollectionsBefore = comicCollectionRows().size
        mergeComicCollections(comicCollections)
        return ImportResult.Done(
            favourites().size - before.first, tags().size - before.second, rules().size - before.third,
            excluded().size - excludedBefore, created, sectionFolders().size - sectionsBefore,
            comics().size - comicsBefore, comicCollections = comicCollectionRows().size - comicCollectionsBefore,
        )
    }

    /** Each collection is found, or created, level by level by its names (ignoring accents and case); its comics are added. */
    private suspend fun mergeComicCollections(incoming: List<BackupComicCollection>) {
        val existing = comicCollectionRows().toMutableList()
        // A comic is in one collection at most: what is already in one stays there.
        val held = comicCollectionItemRows().mapTo(HashSet()) { it.path }
        for (collection in incoming) {
            var parent: Long? = null
            for ((depth, typed) in collection.path.withIndex()) {
                val name = cleanCollectionName(typed) ?: break
                // The order of a collection comes with the file only when the collection is new here: one already here keeps its own.
                val last = depth == collection.path.lastIndex
                parent = existing.firstOrNull { it.parentId == parent && sameCollectionName(it.name, name) }?.id
                    ?: ComicCollectionEntity(
                        id = insertComicCollection(ComicCollectionEntity(name = name, parentId = parent, position = collection.position.takeIf { last })),
                        name = name,
                        parentId = parent,
                    ).also { existing += it }.id
            }
            parent?.let { id ->
                val added = collection.comics.filter { held.add(it) }
                // A new comic of a collection ordered by hand takes the place the file gave it.
                insertComicCollectionItems(added.mapIndexed { index, path -> ComicCollectionItemEntity(id, path, index.takeIf { collection.comicsOrdered }) })
            }
        }
    }

    /** A collection with the same name (ignoring accents and case) gets the folders added; otherwise it is created. Returns how many were created. */
    private suspend fun mergeCollections(incoming: List<BackupCollection>): Int {
        val existing = collectionRows().toMutableList()
        var created = 0
        for (collection in incoming) {
            val name = cleanCollectionName(collection.name) ?: continue
            val id = existing.firstOrNull { sameCollectionName(it.name, name) }?.id
                ?: CollectionEntity(id = insertCollection(CollectionEntity(name = name)), name = name).also {
                    existing += it
                    created++
                }.id
            insertCollectionFolders(collection.folders.map { CollectionFolderEntity(id, it) })
        }
        return created
    }
}
