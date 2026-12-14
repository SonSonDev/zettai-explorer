package com.sonson.zettaiexplorer.data.comic

import com.sonson.zettaiexplorer.domain.ComicProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What the reader writes and reads about one comic. */
interface ComicProgressLog {
    suspend fun get(path: String): ComicProgress?

    /** Remembers [progress] for [path], or forgets the comic when it is null. */
    suspend fun put(path: String, progress: ComicProgress?)
}

/** The reading state of every comic. It follows a comic the app renames or moves. */
class ComicProgressStore(private val dao: ComicProgressDao) : ComicProgressLog {
    val all: Flow<Map<String, ComicProgress>> = dao.observeAll().map { rows -> rows.associate { it.path to it.toProgress() } }

    override suspend fun get(path: String): ComicProgress? = dao.get(path)?.toProgress()

    override suspend fun put(path: String, progress: ComicProgress?) {
        if (progress == null) {
            dao.delete(path)
        } else {
            dao.put(ComicProgressEntity(path, progress.page, progress.pageCount, progress.finished, progress.readAt))
        }
    }

    suspend fun moved(from: String, to: String) = dao.move(from, to)

    private fun ComicProgressEntity.toProgress() = ComicProgress(page, pageCount, finished, readAt)
}
