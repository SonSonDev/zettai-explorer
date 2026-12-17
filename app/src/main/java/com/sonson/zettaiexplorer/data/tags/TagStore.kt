package com.sonson.zettaiexplorer.data.tags

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import com.sonson.zettaiexplorer.domain.TagChange
import com.sonson.zettaiexplorer.domain.cleanTagName
import com.sonson.zettaiexplorer.domain.sameTag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The tags of files and folders. Paths are the keys; [FileOperations][com.sonson.zettaiexplorer.data.files.FileOperations]
 * tells the store when it moved or renamed something so tags follow their file. A tag on a file that no longer exists is
 * kept (a card may come back), it is just never listed.
 */
class TagStore(
    private val dao: ItemTagDao,
    /** Paths never listed: the vault's. */
    private val hidden: (String) -> Boolean = { false },
    /** Emits when what [hidden] says has changed. */
    changes: Flow<Any?> = flowOf(Unit),
) {
    /** The tags of every tagged path, each list sorted by name ignoring case. */
    val tagsByPath: Flow<Map<String, List<String>>> = combine(dao.observeAll(), changes) { rows, _ ->
        rows.filterNot { hidden(it.path) }.groupBy({ it.path }, { it.name }).mapValues { (_, names) -> names.sortedBy { it.lowercase() } }
    }

    /** Adds the tag typed as [typed] to every path. An existing tag with the same spelling ignoring accents and case is reused. */
    suspend fun add(paths: Collection<String>, typed: String) {
        val clean = cleanTagName(typed) ?: return
        val name = dao.names().firstOrNull { sameTag(it, clean) } ?: clean
        dao.add(paths.map { ItemTagEntity(it, name) })
    }

    suspend fun remove(paths: Collection<String>, name: String) {
        if (paths.isNotEmpty()) dao.remove(paths.toList(), name)
    }

    /** [from] was moved or renamed to [to]: the tags on it, and on everything below it, follow. */
    suspend fun moved(from: String, to: String) = dao.move(from, to)

    /** Gives every item that carries [from] the tag [to] instead (several tags may be passed: they all become [to]). */
    suspend fun rename(changes: Collection<TagChange>) = changes.forEach { dao.rename(it.from, it.to) }

    /** Takes [name] off every item. The files are not touched. */
    suspend fun deleteEverywhere(name: String) = dao.deleteEverywhere(name)
}
