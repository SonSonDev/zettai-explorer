package com.sonson.zettaiexplorer.data.rules

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SortRuleDao {
    @Query("SELECT * FROM sort_rule ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<SortRuleEntity>>

    @Insert
    suspend fun add(rule: SortRuleEntity)

    @Query("DELETE FROM sort_rule WHERE id = :id")
    suspend fun delete(id: Long)
}
