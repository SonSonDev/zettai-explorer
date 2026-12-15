package com.sonson.zettaiexplorer.domain

/** How many pages a paged screen shows: one, or two facing pages (a book opened flat). */
enum class ComicPages { Single, Double }

/** How a page turns when the reader swipes: it does not move, slides along (the default), fades, or turns on the spine. */
enum class ComicTurn { None, Slide, Fade, Flip }

/** How many comics keep their stand-alone pages, the newest first. */
const val MaxLoneComics = 50

/** A page wider than tall is already a double page of the book (or a landscape picture): it fills a screen by itself. */
fun isSpread(aspect: Float?): Boolean = aspect != null && aspect > 1f

/**
 * The pages of each screen in the double layout, in reading order. Two portrait pages that follow each other face each other;
 * a spread, a page marked in [alone] and (when [firstAlone]) the cover stand by themselves, and the pairing starts again after
 * them, so a spread (two printed pages in one picture) never shifts what follows. A page whose [aspects] entry is missing counts
 * as a portrait page.
 */
fun comicScreens(pageCount: Int, aspects: Map<Int, Float>, firstAlone: Boolean, alone: Set<Int>): List<List<Int>> {
    fun single(page: Int) = (page == 0 && firstAlone) || page in alone || isSpread(aspects[page])
    val screens = mutableListOf<List<Int>>()
    var page = 0
    while (page < pageCount) {
        if (!single(page) && page + 1 < pageCount && !single(page + 1)) {
            screens += listOf(page, page + 1)
            page += 2
        } else {
            screens += listOf(page)
            page += 1
        }
    }
    return screens
}

fun screenIndexOf(screens: List<List<Int>>, page: Int): Int = screens.indexOfFirst { page in it }.coerceAtLeast(0)

/** The stand-alone pages of each remembered comic as stored: one `1,5,9<TAB>path` line each, newest first. */
fun decodeLonePages(stored: String?): List<Pair<String, Set<Int>>> = stored.orEmpty().lineSequence().mapNotNull { line ->
    val tab = line.indexOf('\t')
    if (tab <= 0 || tab == line.lastIndex) return@mapNotNull null
    val pages = line.substring(0, tab).split(',').mapNotNull { it.toIntOrNull()?.takeIf { page -> page >= 0 } }.toSet()
    if (pages.isEmpty()) null else line.substring(tab + 1) to pages
}.toList()

fun encodeLonePages(comics: List<Pair<String, Set<Int>>>): String =
    comics.joinToString("\n") { (path, pages) -> "${pages.sorted().joinToString(",")}\t$path" }

/** [comics] with [path] now holding [pages] in front (none takes it out); the oldest beyond [MaxLoneComics] go. */
fun withLonePages(comics: List<Pair<String, Set<Int>>>, path: String, pages: Set<Int>): List<Pair<String, Set<Int>>> {
    val others = comics.filter { it.first != path }
    if (pages.isEmpty() || '\n' in path) return others
    return (listOf(path to pages) + others).take(MaxLoneComics)
}
