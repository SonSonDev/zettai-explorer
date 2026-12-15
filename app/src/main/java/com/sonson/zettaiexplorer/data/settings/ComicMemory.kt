package com.sonson.zettaiexplorer.data.settings

import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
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

    val comicPages: Flow<ComicPages>

    suspend fun setComicPages(pages: ComicPages)

    /** Whether the cover (the first page) stands alone in the double layout. */
    val comicFirstAlone: Flow<Boolean>

    suspend fun setComicFirstAlone(alone: Boolean)

    /** The pages of the comic at [path] the reader marked as standing alone in the double layout. */
    suspend fun comicLonePages(path: String): Set<Int>

    suspend fun setComicLonePages(path: String, pages: Set<Int>)

    val comicTurn: Flow<ComicTurn>

    suspend fun setComicTurn(turn: ComicTurn)
}
