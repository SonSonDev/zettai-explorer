package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {
    private fun matches(query: String, name: String) = SearchQuery.of(query).matches(name)

    @Test
    fun aNameContainingTheTextMatches() {
        assertTrue(matches("holiday", "holiday-2024.jpg"))
        assertTrue(matches("2024", "holiday-2024.jpg"))
        assertTrue(matches(".jpg", "holiday-2024.jpg"))
    }

    @Test
    fun caseIsIgnoredOnBothSides() {
        assertTrue(matches("HOLIDAY", "holiday.jpg"))
        assertTrue(matches("holiday", "HOLIDAY.JPG"))
    }

    @Test
    fun accentsAreIgnoredOnBothSides() {
        assertTrue(matches("ete", "Été 2024.jpg"))
        assertTrue(matches("été", "ete.jpg"))
        assertTrue(matches("francois", "François.txt"))
        assertTrue(matches("ñ", "n.txt"))
    }

    @Test
    fun everyWordMustAppearInAnyOrder() {
        assertTrue(matches("2024 holiday", "holiday-2024.jpg"))
        assertFalse(matches("holiday 2023", "holiday-2024.jpg"))
    }

    @Test
    fun extraSpacesAroundWordsAreIgnored() {
        assertTrue(matches("  holiday   2024 ", "holiday-2024.jpg"))
    }

    @Test
    fun anUnrelatedNameDoesNotMatch() {
        assertFalse(matches("holiday", "report.pdf"))
    }

    @Test
    fun blankTextIsNoSearchAndMatchesNothing() {
        assertTrue(SearchQuery.of("").isEmpty)
        assertTrue(SearchQuery.of("   ").isEmpty)
        assertFalse(matches("", "anything.txt"))
        assertFalse(matches("   ", "anything.txt"))
    }

    @Test
    fun aQueryWithTextIsNotEmpty() {
        assertFalse(SearchQuery.of("a").isEmpty)
    }

    @Test
    fun regexCharactersAreLiteral() {
        assertTrue(matches("a.b", "xa.by.txt"))
        assertFalse(matches("a.b", "axb.txt"))
        assertTrue(matches("(1)", "photo (1).jpg"))
    }
}
