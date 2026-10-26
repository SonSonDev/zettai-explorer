package com.sonson.zettaiexplorer.data.audio

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioFolderDao {
    @Query("SELECT * FROM audio_folder ORDER BY path")
    fun observeAll(): Flow<List<AudioFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(row: AudioFolderEntity)

    @Query("DELETE FROM audio_folder WHERE path = :path")
    suspend fun remove(path: String)

    /** Re-points [from] and every folder below it to [to]; same prefix rule as the exclusions (no LIKE). */
    @Query(
        "UPDATE OR REPLACE audio_folder SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
