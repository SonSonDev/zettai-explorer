package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ComicProgressDao {
    @Query("SELECT * FROM comic_progress")
    fun observeAll(): Flow<List<ComicProgressEntity>>

    @Query("SELECT * FROM comic_progress WHERE path = :path")
    suspend fun get(path: String): ComicProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: ComicProgressEntity)

    @Query("DELETE FROM comic_progress WHERE path = :path")
    suspend fun delete(path: String)

    /** Re-points [from] and everything below it to [to]; same prefix rule as the favourites (no LIKE). */
    @Query(
        "UPDATE OR REPLACE comic_progress SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
