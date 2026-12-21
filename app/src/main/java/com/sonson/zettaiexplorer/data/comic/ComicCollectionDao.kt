package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ComicCollectionDao {
    @Query("SELECT * FROM comic_collection ORDER BY name COLLATE NOCASE, id")
    fun observeCollections(): Flow<List<ComicCollectionEntity>>

    @Query("SELECT * FROM comic_collection_item ORDER BY collectionId, path")
    fun observeItems(): Flow<List<ComicCollectionItemEntity>>

    @Insert
    suspend fun insert(row: ComicCollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItems(rows: List<ComicCollectionItemEntity>)

    /** Null puts the collection back in the automatic order. */
    @Query("UPDATE comic_collection SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int?)

    @Query("UPDATE comic_collection_item SET position = :position WHERE collectionId = :id AND path = :path")
    suspend fun setItemPosition(id: Long, path: String, position: Int?)

    @Query("DELETE FROM comic_collection_item WHERE collectionId = :id AND path = :path")
    suspend fun removeItem(id: Long, path: String)

    @Query("UPDATE comic_collection SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE comic_collection SET parentId = :parentId WHERE id = :id")
    suspend fun setParent(id: Long, parentId: Long?)

    /** A comic is in one collection at most: this takes it out of whichever holds it. */
    @Query("DELETE FROM comic_collection_item WHERE path = :path")
    suspend fun removeFromAll(path: String)

    @Query("DELETE FROM comic_collection_item WHERE collectionId = :id")
    suspend fun deleteItems(id: Long)

    @Query("DELETE FROM comic_collection WHERE id = :id")
    suspend fun deleteCollection(id: Long)

    /** Re-points the comic at [from], and every comic below it when it is a folder, to [to]; same prefix rule as favourites (no LIKE). */
    @Query(
        "UPDATE OR REPLACE comic_collection_item SET path = :to || substr(path, length(:from) + 1) " +
            "WHERE path = :from OR substr(path, 1, length(:from) + 1) = :from || '/'",
    )
    suspend fun move(from: String, to: String)
}
