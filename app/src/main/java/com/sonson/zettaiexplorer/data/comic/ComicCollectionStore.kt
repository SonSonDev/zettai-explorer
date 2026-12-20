package com.sonson.zettaiexplorer.data.comic

import com.sonson.zettaiexplorer.domain.ComicCollection
import com.sonson.zettaiexplorer.domain.canMove
import com.sonson.zettaiexplorer.domain.cleanCollectionName
import com.sonson.zettaiexplorer.domain.childrenOf
import com.sonson.zettaiexplorer.domain.hasSibling
import com.sonson.zettaiexplorer.domain.sameCollectionName
import com.sonson.zettaiexplorer.domain.subtreeIds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * The comic collections: named groups of comics that nest; a comic is in at most one. Paths are the keys; `FileOperations` tells the store when it moved or renamed
 * a comic so the collection follows it. A comic that no longer exists is kept (a card may come back).
 */
class ComicCollectionStore(private val dao: ComicCollectionDao) {
    /** Every collection with its comics, sorted by name ignoring case. */
    val collections: Flow<List<ComicCollection>> = combine(dao.observeCollections(), dao.observeItems()) { collections, items ->
        val byCollection = items.groupBy({ it.collectionId }, { it.path })
        collections.map { ComicCollection(it.id, it.name, it.parentId, byCollection[it.id].orEmpty()) }
    }

    /**
     * Makes a collection named [typed] under [parentId] (null: the top level) and returns its id, or the id of the sibling that already has
     * that name (accents and case do not count). Null when the name is empty.
     */
    suspend fun create(typed: String, parentId: Long?): Long? {
        val name = cleanCollectionName(typed) ?: return null
        val known = current().childrenOf(parentId).firstOrNull { sameCollectionName(it.name, name) }
        return known?.id ?: dao.insert(ComicCollectionEntity(name = name, parentId = parentId))
    }

    /** Puts [paths] in [id]. A comic is in one collection at most, so it leaves the one that held it (adding is moving). */
    suspend fun add(id: Long, paths: Collection<String>) {
        paths.forEach { dao.removeFromAll(it) }
        if (paths.isNotEmpty()) dao.addItems(paths.map { ComicCollectionItemEntity(id, it) })
    }

    suspend fun remove(id: Long, paths: Collection<String>) = paths.forEach { dao.removeItem(id, it) }

    /** Renames to [typed]; false when it is empty or a sibling already has that name. */
    suspend fun rename(id: Long, typed: String): Boolean {
        val name = cleanCollectionName(typed) ?: return false
        val all = current()
        val me = all.firstOrNull { it.id == id } ?: return false
        if (all.hasSibling(me.parentId, name, except = id)) return false
        dao.rename(id, name)
        return true
    }

    /** Puts [id] under [parentId] (null: the top level); false when that would loop or a sibling there has the same name. */
    suspend fun move(id: Long, parentId: Long?): Boolean {
        val all = current()
        val me = all.firstOrNull { it.id == id } ?: return false
        if (!all.canMove(id, parentId) || all.hasSibling(parentId, me.name, except = id)) return false
        dao.setParent(id, parentId)
        return true
    }

    /** Deletes [id] and every collection below it; the comics are untouched. */
    suspend fun delete(id: Long) {
        // The deepest first, so a failure half way never leaves a child pointing at a missing parent.
        current().subtreeIds(id).reversed().forEach {
            dao.deleteItems(it)
            dao.deleteCollection(it)
        }
    }

    /** [from] was moved or renamed to [to]: the comics on it, and below it, follow. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)

    private suspend fun current(): List<ComicCollection> = collections.first()
}
