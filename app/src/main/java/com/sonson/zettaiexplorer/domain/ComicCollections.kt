package com.sonson.zettaiexplorer.domain

/**
 * A named group of comics, which may sit in another one (GUNNM holds Last Order and Mars Chronicle). A comic is kept by its path and can be
 * in several collections. Nothing is copied or moved: a collection only lists.
 */
data class ComicCollection(
    val id: Long,
    val name: String,
    val parentId: Long?,
    /** In the order of the collection: the user's when [comicsOrdered], else by path. */
    val comics: List<String>,
    /** Its place among its siblings when they were ordered by hand; null in the automatic order. */
    val position: Int? = null,
    /** Whether the user ordered the comics of this collection by hand. */
    val comicsOrdered: Boolean = false,
)

/**
 * The collections directly under [parent] (null: the top level), in the user's order when they set one (a collection added since comes last),
 * otherwise by name ignoring case; one whose parent is gone counts as top level.
 */
fun List<ComicCollection>.childrenOf(parent: Long?): List<ComicCollection> {
    val ids = mapTo(HashSet()) { it.id }
    return filter { if (parent == null) it.parentId == null || it.parentId !in ids else it.parentId == parent }
        .sortedWith(compareBy({ it.position ?: Int.MAX_VALUE }, { it.name.lowercase() }, { it.id }))
}

/** [id] and every collection below it. */
fun List<ComicCollection>.subtreeIds(id: Long): Set<Long> {
    val found = linkedSetOf(id)
    var grew = true
    while (grew) grew = filter { it.parentId in found }.fold(false) { acc, c -> found.add(c.id) || acc }
    return found
}

/** The collections from the top level down to [id] (empty for null or an unknown id): what a breadcrumb shows. */
fun List<ComicCollection>.trail(id: Long?): List<ComicCollection> {
    val byId = associateBy { it.id }
    val steps = ArrayList<ComicCollection>()
    var next = id?.let(byId::get)
    while (next != null && steps.none { it.id == next!!.id }) {
        steps.add(0, next)
        next = next.parentId?.let(byId::get)
    }
    return steps
}

/** Every comic of [id] and of the collections below it, once each. */
fun List<ComicCollection>.comicsUnder(id: Long): Set<String> {
    val ids = subtreeIds(id)
    return filter { it.id in ids }.flatMapTo(LinkedHashSet()) { it.comics }
}

/** Whether [id] can go under [newParent] (null: the top level): not under itself or one of its own sub-collections. */
fun List<ComicCollection>.canMove(id: Long, newParent: Long?): Boolean = newParent == null || newParent !in subtreeIds(id)

/** Whether a sibling of [parent] already has [name] (accents and case do not count), leaving out [except]. */
fun List<ComicCollection>.hasSibling(parent: Long?, name: String, except: Long? = null): Boolean =
    childrenOf(parent).any { it.id != except && sameCollectionName(it.name, name) }

/** The paths that are in no collection at all. */
fun List<ComicCollection>.uncollected(paths: Collection<String>): List<String> {
    val held = flatMapTo(HashSet()) { it.comics }
    return paths.filter { it !in held }
}

/** Every collection with its depth, each followed by what is below it: the rows of a picker, indented. [skip] and what is below it are left out. */
fun List<ComicCollection>.flattened(skip: Long? = null): List<Pair<ComicCollection, Int>> {
    val rows = ArrayList<Pair<ComicCollection, Int>>()
    fun walk(parent: Long?, depth: Int) {
        for (child in childrenOf(parent)) {
            if (child.id == skip) continue
            rows += child to depth
            walk(child.id, depth + 1)
        }
    }
    walk(null, 0)
    return rows
}

/**
 * The collections worth showing: those holding at least one of [visible] (the comics the wall lists now), and the collections they sit in.
 * An empty one, or one whose comics are all out of sight (the vault is locked, a card is out), is not shown at all: nothing about it,
 * not even its name, may leak.
 */
fun List<ComicCollection>.visibleFor(visible: Set<String>): List<ComicCollection> {
    val byId = associateBy { it.id }
    val shown = HashSet<Long>()
    for (collection in this) {
        if (collection.comics.none { it in visible }) continue
        var next: ComicCollection? = collection
        while (next != null && shown.add(next.id)) next = next.parentId?.let(byId::get)
    }
    return filter { it.id in shown }
}

/** Whether the user ordered by hand the collections under [parent] (null: the top level) or, for a collection, its comics. */
fun List<ComicCollection>.isOrdered(parent: Long?): Boolean =
    childrenOf(parent).any { it.position != null } || (parent != null && firstOrNull { it.id == parent }?.comicsOrdered == true)

/**
 * This list with [item] one place up or down among the [visible] ones: the ones out of sight (a locked vault) keep their places, so the
 * item hops over them. The list itself when it cannot go that way.
 */
fun <T> List<T>.nudged(item: T, up: Boolean, visible: Set<T>): List<T> {
    val from = indexOf(item)
    if (from < 0) return this
    val step = if (up) -1 else 1
    var to = from + step
    while (to in indices && this[to] !in visible) to += step
    if (to !in indices) return this
    return toMutableList().also {
        it.removeAt(from)
        it.add(to, item)
    }
}
