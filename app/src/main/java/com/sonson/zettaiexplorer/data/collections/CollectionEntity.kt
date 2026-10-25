package com.sonson.zettaiexplorer.data.collections

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A named group of folders for the Gallery. The name is free text; uniqueness is kept by [CollectionStore], not by the table. */
@Entity(tableName = "gallery_collection")
data class CollectionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** One folder of a collection, by path: the folder itself is never touched. */
@Entity(tableName = "collection_folder", primaryKeys = ["collectionId", "path"])
data class CollectionFolderEntity(val collectionId: Long, val path: String)
