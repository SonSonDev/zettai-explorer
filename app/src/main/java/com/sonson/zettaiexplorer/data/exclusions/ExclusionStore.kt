package com.sonson.zettaiexplorer.data.exclusions

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The folders excluded from scans. Paths are the keys; `FileOperations` tells the store when it moved or renamed something so an
 * exclusion follows its folder. An exclusion on a folder that no longer exists is kept (a card may come back).
 */
class ExclusionStore(private val dao: ExcludedFolderDao) {
    /** Every excluded path, sorted. */
    val paths: Flow<List<String>> = dao.observeAll().map { rows -> rows.map { it.path } }

    suspend fun add(path: String) = dao.add(ExcludedFolderEntity(path))

    suspend fun remove(path: String) = dao.remove(path)

    suspend fun moved(from: String, to: String) = dao.move(from, to)
}
