package com.sonson.zettaiexplorer.domain

import java.text.Normalizer
import java.util.Locale

/**
 * What the user typed in the search field. A name matches when it contains every typed word, in any order, ignoring case
 * and accents ("ete" finds "Été 2024.jpg"). Blank text has no words and matches nothing: it means "no search".
 */
class SearchQuery private constructor(private val words: List<String>) {
    val isEmpty: Boolean get() = words.isEmpty()

    fun matches(name: String): Boolean {
        if (words.isEmpty()) return false
        val normalized = normalize(name)
        return words.all { it in normalized }
    }

    companion object {
        private val whitespace = Regex("""\s+""")
        private val combiningMarks = Regex("""\p{Mn}+""")

        fun of(text: String): SearchQuery = SearchQuery(normalize(text).split(whitespace).filter { it.isNotEmpty() })

        private fun normalize(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase(Locale.ROOT)
    }
}
