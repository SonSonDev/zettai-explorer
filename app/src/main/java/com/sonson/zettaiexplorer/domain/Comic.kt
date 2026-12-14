package com.sonson.zettaiexplorer.domain

/** Which way the next page is: western books go left to right, manga right to left. */
enum class ReadingDirection { LeftToRight, RightToLeft }

/** How the pages follow each other: one per screen, or all in one vertical strip (webtoons). */
enum class ComicScroll { Paged, Vertical }

/** The page to remember for a comic left on page [page] (from 0) of [pageCount]: none at the start or once the end is reached. */
fun comicResumePage(page: Int, pageCount: Int): Int? = page.takeIf { it > 0 && it < pageCount - 1 }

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
