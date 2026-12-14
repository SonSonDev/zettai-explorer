package com.sonson.zettaiexplorer.domain

/** A filter entry meaning "no tag in [namespace]". A tag never holds a space, so it cannot be mistaken for one. */
fun noTagOf(namespace: String): String = " $namespace"

/** The namespace of a [noTagOf] entry, null for a real tag. */
fun namespaceOfNone(entry: String): String? = if (entry.startsWith(" ")) entry.substring(1) else null

/** A value longer than this makes its namespace a list, one per line, instead of chips. */
private const val LongValue = 16

private const val FoldedRows = 5
private const val FoldedChips = 12

/** What an open namespace shows: its [tags] in order, how many are [hidden] behind "more", and whether they are listed or chips. */
data class TagFold(val tags: List<String>, val hidden: Int, val asList: Boolean, val searchable: Boolean)

/**
 * The most used first. Folded, only the first few and the chosen ones show; [expanded], all those whose value matches [query]
 * (accents and case ignored) and the chosen ones. A single hidden tag is shown rather than announced.
 */
fun foldTags(values: List<String>, usage: (String) -> Int, chosen: (String) -> Boolean, expanded: Boolean, query: String): TagFold {
    val asList = values.any { tagValue(it).length > LongValue }
    val limit = if (asList) FoldedRows else FoldedChips
    val sorted = values.sortedWith(compareByDescending(usage).thenBy { tagValue(it).lowercase() })
    val foldable = sorted.size > limit + 1
    val shown = when {
        !foldable -> sorted
        expanded -> sorted.filter { chosen(it) || filterTags(listOf(tagValue(it)), query).isNotEmpty() }
        else -> sorted.filterIndexed { index, tag -> index < limit || chosen(tag) }
    }
    return TagFold(shown, hidden = if (foldable && !expanded) sorted.size - shown.size else 0, asList = asList, searchable = foldable && expanded)
}
