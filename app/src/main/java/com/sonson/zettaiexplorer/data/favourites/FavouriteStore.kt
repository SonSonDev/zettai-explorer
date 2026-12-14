package com.sonson.zettaiexplorer.data.favourites

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The stars. Paths are the keys; [FileOperations][com.sonson.zettaiexplorer.data.files.FileOperations] tells the store
 * when it moved or renamed something so a favourite follows its file. Whether the target still exists is the caller's
 * business: a missing target is kept, never removed here.
 */
class FavouriteStore(
    private val dao: FavouriteDao,
    /** Paths never listed: the vault's. */
    private val hidden: (String) -> Boolean = { false },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Every favourite path, newest first. */
    val paths: Flow<List<String>> = dao.observeAll().map { rows -> rows.map { it.path }.filterNot(hidden) }

    suspend fun add(paths: Collection<String>) {
        val now = clock()
        dao.add(paths.map { FavouriteEntity(it, now) })
    }

    suspend fun remove(paths: Collection<String>) {
        if (paths.isNotEmpty()) dao.remove(paths.toList())
    }

    /** [from] was moved or renamed to [to]: the favourite on it, and on everything below it, follows. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)
}
