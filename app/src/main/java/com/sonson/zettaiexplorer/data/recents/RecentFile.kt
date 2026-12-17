package com.sonson.zettaiexplorer.data.recents

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

/** A file the user opened in a viewer, and when; its path is the key, so opening it again only moves it to the top. */
@Entity(tableName = "recent_file")
data class RecentEntity(
    @PrimaryKey val path: String,
    val openedAt: Long,
)

@Dao
interface RecentDao {
    @Query("SELECT * FROM recent_file ORDER BY openedAt DESC")
    fun observeAll(): Flow<List<RecentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: RecentEntity)

    @Query("DELETE FROM recent_file WHERE path = :path")
    suspend fun delete(path: String)

    @Query("DELETE FROM recent_file WHERE path IN (:paths)")
    suspend fun deleteAll(paths: List<String>)

    @Query("DELETE FROM recent_file")
    suspend fun clear()

    /** Keeps the [keep] latest and drops the rest. */
    @Query("DELETE FROM recent_file WHERE path NOT IN (SELECT path FROM recent_file ORDER BY openedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    /** Re-points [from] and everything below it to [to]; same prefix rule as the favourites (no LIKE). */
    @Query(
        "UPDATE OR REPLACE recent_file SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
