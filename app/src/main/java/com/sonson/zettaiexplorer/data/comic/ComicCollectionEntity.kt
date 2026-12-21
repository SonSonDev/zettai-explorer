package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A collection of comics; [parentId] is the collection it sits in, null at the top level. Name uniqueness among siblings is kept by the store.
 * [position] is its place among its siblings once the user has ordered them by hand; null means the automatic order (by name). */
@Entity(tableName = "comic_collection")
data class ComicCollectionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val parentId: Long? = null, val position: Int? = null)

/** One comic of a collection, by path: the file is never touched. [position] is set once the user has ordered the comics by hand. */
@Entity(tableName = "comic_collection_item", primaryKeys = ["collectionId", "path"])
data class ComicCollectionItemEntity(val collectionId: Long, val path: String, val position: Int? = null)
