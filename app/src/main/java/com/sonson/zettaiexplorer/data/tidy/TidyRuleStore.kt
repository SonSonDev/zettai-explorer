package com.sonson.zettaiexplorer.data.tidy

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import com.sonson.zettaiexplorer.domain.TidyRule
import com.sonson.zettaiexplorer.domain.parseExtensions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [extensions] are stored as one comma-separated text. */
@Entity(tableName = "tidy_rule")
data class TidyRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val extensions: String,
    val source: String,
    val destination: String,
)

@Dao
interface TidyRuleDao {
    @Query("SELECT * FROM tidy_rule ORDER BY id")
    fun observeAll(): Flow<List<TidyRuleEntity>>

    /** Inserts, or replaces the row of the same id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(row: TidyRuleEntity)

    @Query("DELETE FROM tidy_rule WHERE id = :id")
    suspend fun delete(id: Long)

    /** Re-points [from] and every folder below it to [to]; same prefix rule as the exclusions (no LIKE). */
    @Query(
        "UPDATE tidy_rule SET source = :to || substr(source, length(:from) + 1) " +
            "WHERE source = :from OR substr(source, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun moveSources(from: String, to: String)

    @Query(
        "UPDATE tidy_rule SET destination = :to || substr(destination, length(:from) + 1) " +
            "WHERE destination = :from OR substr(destination, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun moveDestinations(from: String, to: String)
}

/** The lines of the tidy page. `FileOperations` tells the store when it moved or renamed something so a folder is followed. */
class TidyRuleStore(private val dao: TidyRuleDao) {
    val rules: Flow<List<TidyRule>> = dao.observeAll().map { rows ->
        rows.map { TidyRule(it.id, parseExtensions(it.extensions), it.source, it.destination) }
    }

    /** An id of 0 adds a line. */
    suspend fun save(rule: TidyRule) =
        dao.put(TidyRuleEntity(rule.id, rule.extensions.joinToString(","), rule.source, rule.destination))

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun moved(from: String, to: String) {
        dao.moveSources(from, to)
        dao.moveDestinations(from, to)
    }
}
