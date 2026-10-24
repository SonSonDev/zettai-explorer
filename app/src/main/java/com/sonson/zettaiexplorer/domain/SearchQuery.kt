package com.sonson.zettaiexplorer.domain

import java.text.Normalizer
import java.util.Locale

/**
 * What the user typed in the search field. A name matches when it contains every typed word, in any order, ignoring case
 * and accents ("ete" finds "Été 2024.jpg"). A word starting with "#" is a tag ("#voyage"): the items must carry it. Blank
 * text has no words and no tags and matches nothing: it means "no search".
 */
class SearchQuery private constructor(private val words: List<String>, val tags: List<String>) {
    val isEmpty: Boolean get() = words.isEmpty() && tags.isEmpty()

    /** The query names at least one tag, so the answer comes from the tag database, not from walking folders. */
    val hasTags: Boolean get() = tags.isNotEmpty()

    /** Whether [name] contains every word of the query (a query of tags alone accepts any name). */
    fun matchesName(name: String): Boolean {
        if (words.isEmpty()) return true
        val normalized = normalize(name)
        return words.all { it in normalized }
    }

    /** A name search: nothing matches an empty query or one of tags alone (a folder walk has no tags to look at). */
    fun matches(name: String): Boolean = words.isNotEmpty() && matchesName(name)

    /** Whether [itemTags] hold every tag of the query, ignoring accents and case. */
    fun tagsMatch(itemTags: List<String>): Boolean {
        val normalized = itemTags.map(::normalize)
        return tags.all { it in normalized }
    }

    companion object {
        private val whitespace = Regex("""\s+""")

        fun of(text: String): SearchQuery {
            val tokens = normalize(text).split(whitespace).filter { it.isNotEmpty() }
            val (tagTokens, wordTokens) = tokens.partition { it.startsWith('#') }
            return SearchQuery(wordTokens, tagTokens.map { it.trimStart('#') }.filter { it.isNotEmpty() })
        }
    }
}

private val combiningMarks = Regex("""\p{Mn}+""")

/** [text] without accents and case: the form in which names and tags are compared. */
fun normalize(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase(Locale.ROOT)
