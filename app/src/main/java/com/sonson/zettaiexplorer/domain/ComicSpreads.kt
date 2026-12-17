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
    fun single(page: Int) = standsAlone(page, aspects, firstAlone, alone)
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

/** Whether [page] stands by itself by nature: the cover (when [firstAlone]), a page marked in [alone] or a spread. */
fun standsAlone(page: Int, aspects: Map<Int, Float>, firstAlone: Boolean, alone: Set<Int>): Boolean =
    (page == 0 && firstAlone) || page in alone || isSpread(aspects[page])

/**
 * The pages that are alone on their screen only because no partner is left for them (the last page of an odd run, a page followed by a
 * spread or by a page marked alone). Such a page is the first of an unfinished pair, so a book shows it on the side a pair starts.
 */
fun partnerlessPages(screens: List<List<Int>>, aspects: Map<Int, Float>, firstAlone: Boolean, alone: Set<Int>): Set<Int> =
    screens.mapNotNull { it.singleOrNull() }.filterNot { standsAlone(it, aspects, firstAlone, alone) }.toSet()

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

/**
 * What one comic keeps of its own: how its single pages lie (the [side], a [pageSides] entry for one page, the filler [fill]) and
 * the reading choices it sets apart from the defaults of the Settings ([reading] and the rest; null follows the default).
 */
data class ComicOverrides(
    val side: ComicSide = ComicSide.Natural,
    val fill: ComicFill? = null,
    /** A side of its own for single pages (the others follow [side]); Natural is never kept here. */
    val pageSides: Map<Int, ComicSide> = emptyMap(),
    val reading: ComicReading? = null,
    val pages: ComicPages? = null,
    val turn: ComicTurn? = null,
    val firstAlone: Boolean? = null,
    val landscape: ComicLandscape? = null,
) {
    val isDefault: Boolean get() = this == ComicOverrides()

    /** Whether any reading choice (not the pages alone) is set apart from the defaults. */
    val hasReadingChoices: Boolean get() = reading != null || pages != null || turn != null || firstAlone != null || landscape != null

    /** The side [page] lies on when it is alone: its own, else the comic's. */
    fun sideOf(page: Int): ComicSide = pageSides[page] ?: side

    fun withPageSide(page: Int, side: ComicSide): ComicOverrides =
        copy(pageSides = if (side == ComicSide.Natural) pageSides - page else pageSides + (page to side))

    /** Every reading choice back to the defaults. */
    fun withDefaultReading(): ComicOverrides = copy(reading = null, pages = null, turn = null, firstAlone = null, landscape = null)
}

/**
 * Whether a page alone lies on the right half: [side] chosen, else where a book puts it. A page that stands alone (cover, spread, marked)
 * takes the place of a whole page, on the right in left to right and on the left in right to left; a [partnerless] page is the first of
 * a pair that never was, on the left in left to right and on the right in right to left.
 */
fun loneOnRight(side: ComicSide, rightToLeft: Boolean, partnerless: Boolean = false): Boolean = when (side) {
    ComicSide.Natural -> if (partnerless) rightToLeft else !rightToLeft
    ComicSide.Left -> false
    ComicSide.Right -> true
}

/**
 * The overrides of each remembered comic as stored: one line each, newest first, the parts separated by commas and the path after
 * a tab: `Side,Fill,3:Left;7:Right,Reading,Pages,Turn,FirstAlone,Landscape<TAB>path`. An empty part is no override. A line from an
 * earlier version with fewer parts reads as having none of the later ones.
 */
fun decodeOverrides(stored: String?): List<Pair<String, ComicOverrides>> = stored.orEmpty().lineSequence().mapNotNull { line ->
    val tab = line.indexOf('\t')
    if (tab <= 0 || tab == line.lastIndex) return@mapNotNull null
    val parts = line.substring(0, tab).split(',')
    fun part(i: Int) = parts.getOrNull(i)
    fun side(name: String?) = ComicSide.entries.firstOrNull { it.name == name } ?: ComicSide.Natural
    val pageSides = parts.getOrElse(2) { "" }.split(';').mapNotNull { entry ->
        val page = entry.substringBefore(':').toIntOrNull()?.takeIf { it >= 0 } ?: return@mapNotNull null
        side(entry.substringAfter(':', "")).takeIf { it != ComicSide.Natural }?.let { page to it }
    }.toMap()
    val overrides = ComicOverrides(
        side = side(part(0)),
        fill = ComicFill.entries.firstOrNull { it.name == part(1) },
        pageSides = pageSides,
        reading = ComicReading.entries.firstOrNull { it.name == part(3) },
        pages = ComicPages.entries.firstOrNull { it.name == part(4) },
        turn = ComicTurn.entries.firstOrNull { it.name == part(5) },
        firstAlone = part(6)?.toBooleanStrictOrNull(),
        landscape = ComicLandscape.entries.firstOrNull { it.name == part(7) },
    )
    if (overrides.isDefault) null else line.substring(tab + 1) to overrides
}.toList()

fun encodeOverrides(comics: List<Pair<String, ComicOverrides>>): String = comics.joinToString("\n") { (path, o) ->
    listOf(
        o.side.name,
        o.fill?.name.orEmpty(),
        o.pageSides.entries.sortedBy { it.key }.joinToString(";") { "${it.key}:${it.value.name}" },
        o.reading?.name.orEmpty(),
        o.pages?.name.orEmpty(),
        o.turn?.name.orEmpty(),
        o.firstAlone?.toString().orEmpty(),
        o.landscape?.name.orEmpty(),
    ).joinToString(",") + "\t$path"
}

/** [comics] with [path] now holding [overrides] in front (none at all takes it out); the oldest beyond [MaxLoneComics] go. */
fun withOverrides(comics: List<Pair<String, ComicOverrides>>, path: String, overrides: ComicOverrides): List<Pair<String, ComicOverrides>> {
    val others = comics.filter { it.first != path }
    if (overrides.isDefault || '\n' in path) return others
    return (listOf(path to overrides) + others).take(MaxLoneComics)
}

/** The reading defaults of every comic, set in the Settings; a comic can set its own apart (see [ComicOverrides]). */
data class ComicDefaults(
    val reading: ComicReading = ComicReading.LeftToRight,
    val pages: ComicPages = ComicPages.Single,
    val turn: ComicTurn = ComicTurn.Slide,
    val firstAlone: Boolean = true,
    val landscape: ComicLandscape = ComicLandscape.SameAsPortrait,
    val fill: ComicFill = ComicFill.White,
)
