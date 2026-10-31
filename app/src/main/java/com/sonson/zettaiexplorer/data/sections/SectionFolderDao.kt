package com.sonson.zettaiexplorer.data.sections

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SectionFolderDao {
    @Query("SELECT * FROM section_folder ORDER BY section, path")
    fun observeAll(): Flow<List<SectionFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(row: SectionFolderEntity)

    @Query("DELETE FROM section_folder WHERE section = :section AND path = :path")
    suspend fun remove(section: String, path: String)

    /** Re-points [from] and every folder below it to [to], in every section; same prefix rule as the exclusions (no LIKE). */
    @Query(
        "UPDATE OR REPLACE section_folder SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
