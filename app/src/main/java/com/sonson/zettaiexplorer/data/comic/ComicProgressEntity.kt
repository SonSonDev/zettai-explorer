package com.sonson.zettaiexplorer.data.comic

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** Where one comic was left; its path is the key, as for favourites and tags. */
@Entity(tableName = "comic_progress")
data class ComicProgressEntity(
    @PrimaryKey val path: String,
    val page: Int,
    val pageCount: Int,
    val finished: Boolean,
    val readAt: Long,
)
