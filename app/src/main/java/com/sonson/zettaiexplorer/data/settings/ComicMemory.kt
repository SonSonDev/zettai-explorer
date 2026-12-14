package com.sonson.zettaiexplorer.data.settings

import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ReadingDirection
import kotlinx.coroutines.flow.Flow

/** What the comic reader remembers: the reading direction and scroll, and where each recent comic was left. */
interface ComicMemory {
    val comicDirection: Flow<ReadingDirection>

    suspend fun setComicDirection(direction: ReadingDirection)

    val comicScroll: Flow<ComicScroll>

    suspend fun setComicScroll(scroll: ComicScroll)

    suspend fun comicPage(path: String): Int?

    /** Remembers [page] for [path], or forgets the comic when [page] is null. */
    suspend fun setComicPage(path: String, page: Int?)
}
