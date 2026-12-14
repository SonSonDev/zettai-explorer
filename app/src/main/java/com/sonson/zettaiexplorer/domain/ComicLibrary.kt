package com.sonson.zettaiexplorer.domain

import java.io.File

/** A comic archive the media index knows. */
data class IndexedComic(val path: String, val sizeBytes: Long, val modifiedMillis: Long, private val shortened: Boolean = false) {
    val name: String get() = path.substringAfterLast('/')

    /** The name without its extension, as the wall writes it; without what is in brackets when the wall asks for short titles. */
    val title: String get() = name.substringBeforeLast('.').let { if (shortened) shortTitle(it) else it }
}

private val closers = mapOf(')' to '(', ']' to '[', '}' to '{', '）' to '（', '】' to '【')
private val spaces = Regex("\\s+")

/**
 * [title] without what stands between brackets (the brackets too), nested ones included, then with single spaces and none at the
 * ends. A bracket never closed stays as written, and so does the whole title when nothing would be left of it.
 */
fun shortTitle(title: String): String {
    val open = ArrayDeque<Pair<Char, Int>>()
    val hidden = BooleanArray(title.length)
    title.forEachIndexed { index, char ->
        if (char in closers.values) open.addLast(char to index)
        val opener = closers[char] ?: return@forEachIndexed
        val start = open.indexOfLast { it.first == opener }
        if (start < 0) return@forEachIndexed
        hidden.fill(true, open[start].second, index + 1)
        while (open.size > start) open.removeLast()
    }
    val kept = title.filterIndexed { index, _ -> !hidden[index] }
    return kept.replace(spaces, " ").trim().ifEmpty { title }
}

/** How the wall is ordered: by name as a person reads it, or newest first. */
enum class ComicSort { Name, Date }

/** What the comic library lists: the cbz files of the index that are not hidden, are inside [scope] and still exist. */
fun comicLibrary(
    all: List<IndexedComic>,
    scope: FolderScope,
    sort: ComicSort,
    shortTitles: Boolean = false,
    exists: (String) -> Boolean,
): List<IndexedComic> {
    val byName = Comparator<IndexedComic> { a, b -> if (shortTitles) naturalOrder.compare(a.title, b.title) else 0 }
        .then { a, b -> naturalOrder.compare(a.name, b.name) }
        .thenBy { it.path }
    return all
        .filter { it.name.endsWith(".cbz", ignoreCase = true) && !inHiddenPath(it.path) && scope.allows(it.path) && exists(it.path) }
        .map { if (shortTitles) it.copy(shortened = true) else it }
        .sortedWith(if (sort == ComicSort.Name) byName else compareByDescending<IndexedComic> { it.modifiedMillis }.then(byName))
}

/** At most this many comics are offered to continue. */
private const val MaxContinue = 10

/** The comics of the wall that are in progress, the last read first. */
fun comicsToContinue(wall: List<IndexedComic>, progress: Map<String, ComicProgress>): List<IndexedComic> = wall
    .filter { progress[it.path]?.finished == false }
    .sortedByDescending { progress.getValue(it.path).readAt }
    .take(MaxContinue)

/** The comics carrying every tag of [filter] (accents and case ignored); all of them when there is no filter. */
fun comicsWithTags(comics: List<IndexedComic>, tags: Map<String, List<String>>, filter: Collection<String>): List<IndexedComic> =
    if (filter.isEmpty()) {
        comics
    } else {
        comics.filter { comic -> filter.all { wanted -> tags[comic.path].orEmpty().any { sameTag(it, wanted) } } }
    }

/** Which comics the wall shows, by how far they were read. */
enum class ComicStatus { All, InProgress, Unread, Read }

fun comicsOfStatus(comics: List<IndexedComic>, progress: Map<String, ComicProgress>, status: ComicStatus): List<IndexedComic> = when (status) {
    ComicStatus.All -> comics
    ComicStatus.InProgress -> comics.filter { progress[it.path]?.finished == false }
    ComicStatus.Unread -> comics.filter { it.path !in progress }
    ComicStatus.Read -> comics.filter { progress[it.path]?.finished == true }
}
