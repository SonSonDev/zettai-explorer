package com.sonson.zettaiexplorer.data.exclusions

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [ExclusionStoreTest]. */
class FakeExcludedFolderDao : ExcludedFolderDao {
    private val rows = MutableStateFlow<List<ExcludedFolderEntity>>(emptyList())

    override fun observeAll() = rows.map { list -> list.sortedBy { it.path } }

    override suspend fun add(row: ExcludedFolderEntity) {
        if (rows.value.none { it.path == row.path }) rows.value += row
    }

    override suspend fun remove(path: String) {
        rows.value = rows.value.filterNot { it.path == path }
    }

    override suspend fun move(from: String, to: String) {
        rows.value = rows.value.map {
            if (it.path == from || it.path.startsWith("$from/")) ExcludedFolderEntity(to + it.path.substring(from.length)) else it
        }.distinctBy { it.path }
    }
}
