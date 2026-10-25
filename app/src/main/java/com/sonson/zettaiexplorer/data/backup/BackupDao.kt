package com.sonson.zettaiexplorer.data.backup

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderEntity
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
    ): ImportResult.Done {
        val before = Triple(favourites().size, tags().size, rules().size)
        val excludedBefore = excluded().size
        insertFavourites(favourites)
        insertTags(tags)
        insertExcluded(excluded)
        val known = rules().map { it.copy(id = 0) }.toHashSet()
        insertRules(rules.map { it.copy(id = 0) }.filter { known.add(it) })
        return ImportResult.Done(favourites().size - before.first, tags().size - before.second, rules().size - before.third, excluded().size - excludedBefore)
    }
}
