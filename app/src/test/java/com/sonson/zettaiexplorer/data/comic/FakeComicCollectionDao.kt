package com.sonson.zettaiexplorer.data.comic

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [ComicCollectionDao] for the ViewModel tests; the SQL itself is covered by [ComicCollectionStoreTest]. */
class FakeComicCollectionDao : ComicCollectionDao {
    private val collections = MutableStateFlow<List<ComicCollectionEntity>>(emptyList())
    private val items = MutableStateFlow<List<ComicCollectionItemEntity>>(emptyList())
    private var nextId = 1L

    override fun observeCollections(): Flow<List<ComicCollectionEntity>> =
        collections.map { list -> list.sortedWith(compareBy({ it.name.lowercase() }, { it.id })) }

    override fun observeItems(): Flow<List<ComicCollectionItemEntity>> =
        items.map { list -> list.sortedWith(compareBy({ it.collectionId }, { it.path })) }

    override suspend fun insert(row: ComicCollectionEntity): Long {
        val id = nextId++
        collections.value = collections.value + row.copy(id = id)
        return id
    }

    override suspend fun addItems(rows: List<ComicCollectionItemEntity>) {
        rows.forEach { row -> if (row !in items.value) items.value = items.value + row }
    }

    override suspend fun setPosition(id: Long, position: Int?) {
        collections.value = collections.value.map { if (it.id == id) it.copy(position = position) else it }
    }

    override suspend fun setItemPosition(id: Long, path: String, position: Int?) {
        items.value = items.value.map { if (it.collectionId == id && it.path == path) it.copy(position = position) else it }
    }

    override suspend fun removeItem(id: Long, path: String) {
        items.value = items.value.filterNot { it.collectionId == id && it.path == path }
    }

    override suspend fun rename(id: Long, name: String) {
        collections.value = collections.value.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun setParent(id: Long, parentId: Long?) {
        collections.value = collections.value.map { if (it.id == id) it.copy(parentId = parentId) else it }
    }

    override suspend fun removeFromAll(path: String) {
        items.value = items.value.filterNot { it.path == path }
    }

    override suspend fun deleteItems(id: Long) {
        items.value = items.value.filterNot { it.collectionId == id }
    }

    override suspend fun deleteCollection(id: Long) {
        collections.value = collections.value.filterNot { it.id == id }
    }

    override suspend fun move(from: String, to: String) {
        items.value = items.value.map {
            if (it.path == from || it.path.startsWith("$from/")) it.copy(path = to + it.path.substring(from.length)) else it
        }.distinct()
    }
}
