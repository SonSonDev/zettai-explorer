package com.sonson.zettaiexplorer.data.tags

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemTagDao {
    @Query("SELECT * FROM item_tag ORDER BY path, name")
    fun observeAll(): Flow<List<ItemTagEntity>>

    @Query("SELECT DISTINCT name FROM item_tag")
    suspend fun names(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(rows: List<ItemTagEntity>)

    @Query("DELETE FROM item_tag WHERE name = :name AND path IN (:paths)")
    suspend fun remove(paths: List<String>, name: String)

    /** Re-points [from] and everything below it to [to]; same prefix rule as the favourites (no LIKE). */
    @Query(
        "UPDATE OR REPLACE item_tag SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)

    /** Gives [from] the name [to] on every item; an item that carries [to] already keeps one row (a merge). */
    @Query("UPDATE OR REPLACE item_tag SET name = :to WHERE name = :from")
    suspend fun rename(from: String, to: String)

    @Query("DELETE FROM item_tag WHERE name = :name")
    suspend fun deleteEverywhere(name: String)
}
