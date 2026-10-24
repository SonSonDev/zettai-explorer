package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A starred file or folder. The path is the key: the file system stays the truth, this table only remembers the star. */
@Entity(tableName = "favourite")
data class FavouriteEntity(
    @PrimaryKey val path: String,
    val addedAt: Long,
)
