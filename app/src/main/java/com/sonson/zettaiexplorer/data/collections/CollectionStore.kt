package com.sonson.zettaiexplorer.data.collections

import com.sonson.zettaiexplorer.domain.GalleryCollection
import com.sonson.zettaiexplorer.domain.cleanCollectionName
import com.sonson.zettaiexplorer.domain.sameCollectionName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * The Gallery's collections: named groups of folders. Paths are the keys; `FileOperations` tells the store when it moved or
 * renamed a folder so a collection follows it. A folder that no longer exists is kept (a card may come back).
 */
class CollectionStore(private val dao: CollectionDao) {
    /** Every collection with its folders, sorted by name ignoring case. */
    val collections: Flow<List<GalleryCollection>> = combine(dao.observeCollections(), dao.observeFolders()) { collections, folders ->
        val byCollection = folders.groupBy({ it.collectionId }, { it.path })
        collections.map { GalleryCollection(it.id, it.name, byCollection[it.id].orEmpty()) }
    }

    /**
     * Makes a collection named [typed] holding [folders] and returns its id, or the id of the collection that already has that name
     * (ignoring accents and case), to which the folders are added. Null when the name is empty.
     */
    suspend fun createOrAdd(typed: String, folders: Collection<String>): Long? {
        val name = cleanCollectionName(typed) ?: return null
        val known = existing().firstOrNull { sameCollectionName(it.name, name) }
        val id = known?.id ?: dao.insert(CollectionEntity(name = name))
        addFolders(id, folders)
        return id
    }

    suspend fun addFolders(id: Long, folders: Collection<String>) {
        if (folders.isNotEmpty()) dao.addFolders(folders.map { CollectionFolderEntity(id, it) })
    }

    suspend fun removeFolder(id: Long, path: String) = dao.removeFolder(id, path)

    /** Renames to [typed]; false when it is empty or another collection already has that name. */
    suspend fun rename(id: Long, typed: String): Boolean {
        val name = cleanCollectionName(typed) ?: return false
        if (existing().any { it.id != id && sameCollectionName(it.name, name) }) return false
        dao.rename(id, name)
        return true
    }

    suspend fun delete(id: Long) {
        dao.deleteFolders(id)
        dao.deleteCollection(id)
    }

    /** [from] was moved or renamed to [to]: the collection folders on it, and below it, follow. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)

    private suspend fun existing(): List<CollectionEntity> = dao.observeCollections().first()
}
