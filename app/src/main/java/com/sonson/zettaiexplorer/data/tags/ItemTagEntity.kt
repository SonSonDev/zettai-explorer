package com.sonson.zettaiexplorer.data.tags

import androidx.room3.Entity

/** One tag on one file or folder. The path is the key (the file system stays the truth); [name] keeps the user's spelling. */
@Entity(tableName = "item_tag", primaryKeys = ["path", "name"])
data class ItemTagEntity(
    val path: String,
    val name: String,
)
