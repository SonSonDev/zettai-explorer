package com.sonson.zettaiexplorer.data.collections

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    @Query("SELECT * FROM gallery_collection ORDER BY name COLLATE NOCASE, id")
    fun observeCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collection_folder ORDER BY collectionId, path")
    fun observeFolders(): Flow<List<CollectionFolderEntity>>

    @Insert
    suspend fun insert(row: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFolders(rows: List<CollectionFolderEntity>)

    @Query("DELETE FROM collection_folder WHERE collectionId = :id AND path = :path")
    suspend fun removeFolder(id: Long, path: String)

    @Query("UPDATE gallery_collection SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collection_folder WHERE collectionId = :id")
    suspend fun deleteFolders(id: Long)

    @Query("DELETE FROM gallery_collection WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    /** Re-points [from] and every collection folder below it to [to]; same prefix rule as favourites and tags (no LIKE). */
    @Query(
        "UPDATE OR REPLACE collection_folder SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
