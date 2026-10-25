package com.sonson.zettaiexplorer.data.collections

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [CollectionDao] for the ViewModel tests; the SQL itself is covered by [CollectionStoreTest]. */
class FakeCollectionDao : CollectionDao {
    private val collections = MutableStateFlow<List<CollectionEntity>>(emptyList())
    private val folders = MutableStateFlow<List<CollectionFolderEntity>>(emptyList())
    private var nextId = 1L

    override fun observeCollections(): Flow<List<CollectionEntity>> =
        collections.map { list -> list.sortedWith(compareBy({ it.name.lowercase() }, { it.id })) }

    override fun observeFolders(): Flow<List<CollectionFolderEntity>> =
        folders.map { list -> list.sortedWith(compareBy({ it.collectionId }, { it.path })) }

    override suspend fun insert(row: CollectionEntity): Long {
        val id = nextId++
        collections.value = collections.value + row.copy(id = id)
        return id
    }

    override suspend fun addFolders(rows: List<CollectionFolderEntity>) {
        rows.forEach { row -> if (folders.value.none { it == row }) folders.value = folders.value + row }
    }

    override suspend fun removeFolder(id: Long, path: String) {
        folders.value = folders.value.filterNot { it.collectionId == id && it.path == path }
    }

    override suspend fun rename(id: Long, name: String) {
        collections.value = collections.value.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun deleteFolders(id: Long) {
        folders.value = folders.value.filterNot { it.collectionId == id }
    }

    override suspend fun deleteCollection(id: Long) {
        collections.value = collections.value.filterNot { it.id == id }
    }

    override suspend fun move(from: String, to: String) {
        folders.value = folders.value.map {
            if (it.path == from || it.path.startsWith("$from/")) it.copy(path = to + it.path.substring(from.length)) else it
        }.distinct()
    }
}
