package com.sonson.zettaiexplorer.data.settings

import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ReadingDirection
import kotlinx.coroutines.flow.Flow

/** The comic reader's settings: the reading direction and the scroll. Where each comic was left is in the database. */
interface ComicMemory {
    val comicDirection: Flow<ReadingDirection>

    suspend fun setComicDirection(direction: ReadingDirection)

    val comicLandscape: Flow<ComicLandscape>

    suspend fun setComicLandscape(choice: ComicLandscape)

    val comicScroll: Flow<ComicScroll>

    suspend fun setComicScroll(scroll: ComicScroll)
}
