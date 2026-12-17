package com.sonson.zettaiexplorer.domain

/** Where page [page] lies once the pages in [removed] are gone: the pages before it that left each take one place off it. */
fun pageAfterRemoval(page: Int, removed: Set<Int>): Int = page - removed.count { it < page }

/**
 * The page to show again after [removed] left a comic that was on [page]: the same page when it stayed, else the one that now
 * lies where it was (the next one that stayed), kept inside the [newCount] pages left.
 */
fun pageToShowAfterRemoval(page: Int, removed: Set<Int>, newCount: Int): Int =
    pageAfterRemoval(page, removed).coerceIn(0, (newCount - 1).coerceAtLeast(0))

/** Marks on pages (pages on their own, say) once [removed] are gone: those on a removed page are dropped, the others renumbered. */
fun Set<Int>.afterRemoval(removed: Set<Int>): Set<Int> = filterNot { it in removed }.map { pageAfterRemoval(it, removed) }.toSet()

/** The comic's own choices once [removed] pages are gone: a side set for a removed page goes with it, the others follow their page. */
fun ComicOverrides.afterRemoval(removed: Set<Int>): ComicOverrides =
    copy(pageSides = pageSides.filterKeys { it !in removed }.mapKeys { pageAfterRemoval(it.key, removed) })
