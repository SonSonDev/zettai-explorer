package com.sonson.zettaiexplorer.domain

private const val MaxCollectionNameLength = 60

/** A named group of folders; its media are those lying in them or below. It copies and moves nothing. */
data class GalleryCollection(val id: Long, val name: String, val folders: List<String>)

/** A typed collection name as it will be stored: trimmed, inner whitespace collapsed, at most 60 characters. Null when nothing is left. */
fun cleanCollectionName(typed: String): String? =
    typed.trim().replace(Regex("""\s+"""), " ").take(MaxCollectionNameLength).trim().takeIf { it.isNotEmpty() }

/** Whether two names are the same collection: accents and case do not count. */
fun sameCollectionName(a: String, b: String): Boolean = normalize(a) == normalize(b)

/** Whether [path] lies in one of [folders] or below it, by whole path steps ("/a/bc" is not in "/a/b"). */
fun inAnyFolder(path: String, folders: Collection<String>): Boolean = folders.any { folder ->
    val prefix = folder.trimEnd('/')
    path == prefix || path.startsWith("$prefix/")
}

/** The entries of [collection]: those whose file lies in one of its folders or below, in the order given. */
fun collectionEntries(entries: List<FileEntry>, collection: GalleryCollection): List<FileEntry> =
    entries.filter { inAnyFolder(it.path, collection.folders) }

/** What the Collections view shows for one collection: how many media it holds and the newest one as its cover (null when empty). */
data class CollectionSummary(val collection: GalleryCollection, val itemCount: Int, val cover: FileEntry?)

/** One summary per collection, in the order of [collections]; [entries] are newest first, so the first one found is the cover. */
fun collectionSummaries(entries: List<FileEntry>, collections: List<GalleryCollection>): List<CollectionSummary> =
    collections.map { collection ->
        val inside = collectionEntries(entries, collection)
        CollectionSummary(collection, inside.size, inside.firstOrNull())
    }
