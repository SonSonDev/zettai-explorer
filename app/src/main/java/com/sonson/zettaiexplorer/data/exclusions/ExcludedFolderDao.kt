package com.sonson.zettaiexplorer.data.exclusions

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExcludedFolderDao {
    @Query("SELECT * FROM excluded_folder ORDER BY path")
    fun observeAll(): Flow<List<ExcludedFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(row: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folder WHERE path = :path")
    suspend fun remove(path: String)

    /** Re-points [from] and every excluded folder below it to [to]; same prefix rule as favourites and tags (no LIKE). */
    @Query(
        "UPDATE OR REPLACE excluded_folder SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
