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
 * a comic so the collection follows it. A comic that no longer exists is kept (a card may come back). A collection left with no comic in it or below it is deleted,
 * so none is ever stored empty.
 */
class ComicCollectionStore(private val dao: ComicCollectionDao) {
    /** Every collection with its comics, sorted by name ignoring case (the sub-collections' order is applied by `childrenOf`). */
    val collections: Flow<List<ComicCollection>> = combine(dao.observeCollections(), dao.observeItems()) { collections, items ->
        val byCollection = items.groupBy { it.collectionId }
        collections.map { row ->
            val mine = byCollection[row.id].orEmpty().sortedWith(compareBy({ it.position ?: Int.MAX_VALUE }, { it.path }))
            ComicCollection(row.id, row.name, row.parentId, mine.map { it.path }, row.position, comicsOrdered = mine.any { it.position != null })
        }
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
        val before = current()
        paths.forEach { dao.removeFromAll(it) }
        if (paths.isNotEmpty()) dao.addItems(paths.map { ComicCollectionItemEntity(id, it) })
        pruneEmptied(before)
    }

    suspend fun remove(id: Long, paths: Collection<String>) {
        val before = current()
        paths.forEach { dao.removeItem(id, it) }
        pruneEmptied(before)
    }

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

    /** Fixes the order of the collections under a parent: [orderedIds] is the whole list, first to last. */
    suspend fun setOrder(orderedIds: List<Long>) = orderedIds.forEachIndexed { index, id -> dao.setPosition(id, index) }

    /** Fixes the order of the comics of [id]: [orderedPaths] is the whole list, first to last. */
    suspend fun setComicOrder(id: Long, orderedPaths: List<String>) = orderedPaths.forEachIndexed { index, path -> dao.setItemPosition(id, path, index) }

    /** Back to the automatic order for what is under [parent] (null: the top level): its sub-collections and, for a collection, its comics. */
    suspend fun clearOrder(parent: Long?) {
        val all = current()
        all.childrenOf(parent).forEach { dao.setPosition(it.id, null) }
        parent?.let { id -> all.firstOrNull { it.id == id }?.comics?.forEach { dao.setItemPosition(id, it, null) } }
    }

    /** [from] was moved or renamed to [to]: the comics on it, and below it, follow. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)

    /**
     * A collection that had a comic in it or below it ([before]) and has none now has no reason to exist (the screens would not show it): it goes.
     * One just created and not filled yet is left alone. Only the database is consulted, so a collection whose comics are merely out of sight
     * (locked vault, absent card) stays.
     */
    private suspend fun pruneEmptied(before: List<ComicCollection>) {
        fun holdsComics(all: List<ComicCollection>, id: Long): Boolean {
            val byId = all.associateBy { it.id }
            return all.subtreeIds(id).any { byId[it]?.comics?.isNotEmpty() == true }
        }
        val now = current()
        before.filter { holdsComics(before, it.id) && !holdsComics(now, it.id) }.forEach { dao.deleteCollection(it.id) }
    }

    private suspend fun current(): List<ComicCollection> = collections.first()
}
