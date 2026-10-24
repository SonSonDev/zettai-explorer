package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavouriteDao {
    @Query("SELECT * FROM favourite ORDER BY addedAt DESC, path")
    fun observeAll(): Flow<List<FavouriteEntity>>

    @Query("SELECT * FROM favourite ORDER BY addedAt DESC, path")
    suspend fun all(): List<FavouriteEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(favourites: List<FavouriteEntity>)

    @Query("DELETE FROM favourite WHERE path IN (:paths)")
    suspend fun remove(paths: List<String>)

    /**
     * Re-points [from] and everything below it to [to]. A plain prefix test, not LIKE, because "_" and "%" are legal in
     * file names. A favourite already sitting at the new path is replaced.
     */
    @Query(
        "UPDATE OR REPLACE favourite SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
