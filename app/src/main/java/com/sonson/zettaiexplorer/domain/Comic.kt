package com.sonson.zettaiexplorer.domain

/** Which way the next page is: western books go left to right, manga right to left. */
enum class ReadingDirection { LeftToRight, RightToLeft }

/** How the pages follow each other: one per screen, or all in one vertical strip (webtoons). */
enum class ComicScroll { Paged, Vertical }

/** What a screen wider than tall shows: the same as in portrait, or a strip of pages side by side. */
enum class ComicLandscape { SameAsPortrait, Strip }

/** How the pages are laid out right now. */
enum class ComicLayout { Paged, Double, Vertical, Sideways }

fun comicLayout(
    scroll: ComicScroll,
    landscapeChoice: ComicLandscape,
    landscape: Boolean,
    pages: ComicPages = ComicPages.Single,
): ComicLayout = when {
    landscape && landscapeChoice == ComicLandscape.Strip -> ComicLayout.Sideways
    scroll == ComicScroll.Vertical -> ComicLayout.Vertical
    pages == ComicPages.Double -> ComicLayout.Double
    else -> ComicLayout.Paged
}

/** The reading panel's one choice of direction: down the strip, or sideways either way. */
enum class ComicReading { TopToBottom, LeftToRight, RightToLeft }

/** What the panel shows as chosen: the vertical strip reads downwards whatever the kept direction. */
fun comicReading(layout: ComicLayout, direction: ReadingDirection): ComicReading = when {
    layout == ComicLayout.Vertical -> ComicReading.TopToBottom
    direction == ReadingDirection.RightToLeft -> ComicReading.RightToLeft
    else -> ComicReading.LeftToRight
}

/** Where a comic was left: the [page] (from 0) of [pageCount], whether its last page was reached, and when. */
data class ComicProgress(val page: Int, val pageCount: Int, val finished: Boolean, val readAt: Long) {
    /** The page to open on: the start again once the end was reached. */
    val resumePage: Int get() = if (finished) 0 else page

    /** How far it was read, from 0 to 1. */
    val fraction: Float get() = if (pageCount <= 0) 0f else ((page + 1f) / pageCount).coerceIn(0f, 1f)
}

/**
 * What to remember after page [page] was shown, given what was remembered [before]: nothing for a comic only opened on its
 * first page, and a finished comic stays finished until it is read again past that first page.
 */
fun progressAfter(before: ComicProgress?, page: Int, pageCount: Int, now: Long): ComicProgress? = when {
    page >= pageCount - 1 -> ComicProgress(page, pageCount, finished = true, readAt = now)
    page > 0 -> ComicProgress(page, pageCount, finished = false, readAt = now)
    else -> before?.takeIf { it.finished }
}

/** The pictures a comic page can be. A GIF page shows its first frame. */
private val pageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")

/**
 * The entries of a comic archive that are pages, in reading order: pictures only, without hidden files or the copies macOS adds,
 * ordered as a person reads the names (page2 before page10), folder by folder.
 */
fun comicPageNames(entries: List<String>): List<String> = entries
    .filter { name ->
        val parts = name.split('/', '\\')
        parts.none { it.startsWith(".") || it == "__MACOSX" } &&
            parts.last().substringAfterLast('.', "").lowercase() in pageExtensions
    }
    .sortedWith(naturalOrder)

/** Compares names with their runs of digits read as numbers, ignoring case. */
internal val naturalOrder = Comparator<String> { a, b ->
    var i = 0
    var j = 0
    var result = 0
    while (result == 0 && i < a.length && j < b.length) {
        if (a[i].isDigit() && b[j].isDigit()) {
            val endA = digitsEnd(a, i)
            val endB = digitsEnd(b, j)
            val numberA = a.substring(i, endA).trimStart('0')
            val numberB = b.substring(j, endB).trimStart('0')
            result = if (numberA.length != numberB.length) numberA.length - numberB.length else numberA.compareTo(numberB)
            i = endA
            j = endB
        } else {
            result = rank(a[i]).compareTo(rank(b[j]))
            i++
            j++
        }
    }
    if (result != 0) result else (a.length - i) - (b.length - j)
}

// A folder's content stays together: the separator sorts before any character of a name.
private fun rank(char: Char): Int = if (char == '/' || char == '\\') 0 else char.lowercaseChar().code

private fun digitsEnd(text: String, from: Int): Int {
    var end = from
    while (end < text.length && text[end].isDigit()) end++
    return end
}

/** How many comics the reader remembers after the one it opens: the list travels in the saved navigation state. */
private const val MaxFollowing = 50

/** The comics that come after [path] in [list] (the wall or the folder it was opened from), in that order. */
fun comicsAfter(list: List<String>, path: String): List<String> {
    val at = list.indexOf(path)
    return if (at < 0) emptyList() else list.drop(at + 1).take(MaxFollowing)
}

/**
 * The size of a page's thumbnail: its longest side is [longest] pixels, its shape is kept and it is never enlarged.
 * Returns the pair (width, height).
 */
fun thumbnailSize(width: Int, height: Int, longest: Int): Pair<Int, Int> {
    val big = maxOf(width, height)
    if (big <= longest || width <= 0 || height <= 0) return width to height
    val factor = longest.toDouble() / big
    return (width * factor).toInt().coerceAtLeast(1) to (height * factor).toInt().coerceAtLeast(1)
}
