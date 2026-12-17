package com.sonson.zettaiexplorer.data.tags

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [TagStoreTest]. */
class FakeItemTagDao : ItemTagDao {
    private val rows = MutableStateFlow<List<ItemTagEntity>>(emptyList())

    override fun observeAll() = rows.map { list -> list.sortedWith(compareBy<ItemTagEntity> { it.path }.thenBy { it.name }) }

    override suspend fun names() = rows.value.map { it.name }.distinct()

    override suspend fun add(rows: List<ItemTagEntity>) {
        this.rows.value += rows.filter { new -> this.rows.value.none { it == new } }
    }

    override suspend fun remove(paths: List<String>, name: String) {
        rows.value = rows.value.filterNot { it.path in paths && it.name == name }
    }

    override suspend fun move(from: String, to: String) {
        rows.value = rows.value.map {
            if (it.path == from || it.path.startsWith("$from/")) it.copy(path = to + it.path.substring(from.length)) else it
        }.distinct()
    }

    override suspend fun rename(from: String, to: String) {
        rows.value = rows.value.map { if (it.name == from) it.copy(name = to) else it }.distinct()
    }

    override suspend fun deleteEverywhere(name: String) {
        rows.value = rows.value.filterNot { it.name == name }
    }
}
