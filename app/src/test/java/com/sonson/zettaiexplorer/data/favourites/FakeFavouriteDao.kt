package com.sonson.zettaiexplorer.data.favourites

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory stand-in for the DAO in ViewModel tests; the real SQL is covered by [FavouriteStoreTest]. */
class FakeFavouriteDao : FavouriteDao {
    private val rows = MutableStateFlow<List<FavouriteEntity>>(emptyList())

    override fun observeAll() = rows.map { list -> list.sortedWith(compareByDescending<FavouriteEntity> { it.addedAt }.thenBy { it.path }) }

    override suspend fun all() = rows.value

    override suspend fun add(favourites: List<FavouriteEntity>) {
        rows.value += favourites.filter { new -> rows.value.none { it.path == new.path } }
    }

    override suspend fun remove(paths: List<String>) {
        rows.value = rows.value.filter { it.path !in paths }
    }

    override suspend fun move(from: String, to: String) {
        rows.value = rows.value.map {
            if (it.path == from || it.path.startsWith("$from/")) it.copy(path = to + it.path.substring(from.length)) else it
        }.distinctBy { it.path }
    }
}
