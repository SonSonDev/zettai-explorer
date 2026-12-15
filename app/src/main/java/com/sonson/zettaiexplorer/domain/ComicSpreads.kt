package com.sonson.zettaiexplorer.domain

/** How many pages a paged screen shows: one, or two facing pages (a book opened flat). */
enum class ComicPages { Single, Double }

/** How a page turns when the reader swipes: it does not move, slides along (the default), fades, or curls from a corner. */
enum class ComicTurn { None, Slide, Fade, Curl }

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

/** Where a page alone lies in the double layout, for one comic: on the side a book puts it (the turn's side), or the left or the right. */
enum class ComicSide { Natural, Left, Right }

/** The colour of the plain page that fills the empty side of a page alone. */
enum class ComicFill(val argb: Long) {
    White(0xFFFFFFFF),
    Black(0xFF000000),
    Paper(0xFFF2EBDD),
    Gray(0xFF808080),
}

/** What one comic keeps about its pages alone: the side, and a colour of its own ([fill] null follows the default). */
data class ComicFilling(
    val side: ComicSide = ComicSide.Natural,
    val fill: ComicFill? = null,
    /** A side of its own for single pages (the others follow [side]); Natural is never kept here. */
    val pageSides: Map<Int, ComicSide> = emptyMap(),
) {
    val isDefault: Boolean get() = side == ComicSide.Natural && fill == null && pageSides.isEmpty()

    /** The side [page] lies on when it is alone: its own, else the comic's. */
    fun sideOf(page: Int): ComicSide = pageSides[page] ?: side

    fun withPageSide(page: Int, side: ComicSide): ComicFilling =
        copy(pageSides = if (side == ComicSide.Natural) pageSides - page else pageSides + (page to side))
}

/** Whether a page alone lies on the right half: [side] chosen, else the right in left to right and the left in right to left. */
fun loneOnRight(side: ComicSide, rightToLeft: Boolean): Boolean = when (side) {
    ComicSide.Natural -> !rightToLeft
    ComicSide.Left -> false
    ComicSide.Right -> true
}

/**
 * The fillings of each remembered comic as stored: one `Side,Fill,3:Left;7:Right<TAB>path` line each (Fill empty for the default,
 * the last part for the pages with a side of their own), newest first.
 */
fun decodeFillings(stored: String?): List<Pair<String, ComicFilling>> = stored.orEmpty().lineSequence().mapNotNull { line ->
    val tab = line.indexOf('\t')
    if (tab <= 0 || tab == line.lastIndex) return@mapNotNull null
    val parts = line.substring(0, tab).split(',')
    fun side(name: String?) = ComicSide.entries.firstOrNull { it.name == name } ?: ComicSide.Natural
    val pageSides = parts.getOrElse(2) { "" }.split(';').mapNotNull { entry ->
        val page = entry.substringBefore(':').toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
        side(entry.substringAfter(':', "")).takeIf { it != ComicSide.Natural }?.let { page to it }
    }.toMap()
    val filling = ComicFilling(
        side(parts.getOrNull(0)),
        ComicFill.entries.firstOrNull { it.name == parts.getOrNull(1) },
        pageSides,
    )
    if (filling.isDefault) null else line.substring(tab + 1) to filling
}.toList()

fun encodeFillings(comics: List<Pair<String, ComicFilling>>): String =
    comics.joinToString("\n") { (path, f) -> "${f.side.name},${f.fill?.name.orEmpty()},${f.pageSides.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value.name}" }}\t$path" }

/** [comics] with [path] now holding [filling] in front (the default takes it out); the oldest beyond [MaxLoneComics] go. */
fun withFilling(comics: List<Pair<String, ComicFilling>>, path: String, filling: ComicFilling): List<Pair<String, ComicFilling>> {
    val others = comics.filter { it.first != path }
    if (filling.isDefault || '\n' in path) return others
    return (listOf(path to filling) + others).take(MaxLoneComics)
}
