package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagNameTest {
    @Test
    fun aTypedNameIsTrimmedAndLosesItsHash() = assertEquals("voyage", cleanTagName("  #voyage "))

    @Test
    fun innerSpacesBecomeDashesSoTheTagCanBeSearched() = assertEquals("road-trip", cleanTagName("road   trip"))

    @Test
    fun nothingLeftMeansNoTag() {
        assertNull(cleanTagName("   "))
        assertNull(cleanTagName("#"))
    }

    @Test
    fun aLongNameIsCutAtFortyCharacters() = assertEquals(40, cleanTagName("a".repeat(100))!!.length)

    @Test
    fun accentsAndCaseDoNotMakeAnotherTag() {
        assertTrue(sameTag("Été", "ete"))
        assertFalse(sameTag("ete", "etes"))
    }

    private val inUse = listOf("Été", "voyage", "famille")

    @Test
    fun theFilterIgnoresCaseAndAccentsAndKeepsEverythingWhenEmpty() {
        assertEquals(listOf("Été"), filterTags(inUse, " ete "))
        assertEquals(listOf("voyage"), filterTags(inUse, "OYA"))
        assertEquals(inUse, filterTags(inUse, "  "))
        assertEquals(emptyList<String>(), filterTags(inUse, "zzz"))
    }

    @Test
    fun aTagCanBeCreatedOnlyWhenNoneHasTheSameSpelling() {
        assertTrue(canCreateTag(inUse, "montagne"))
        assertFalse(canCreateTag(inUse, "ETE"))
        assertFalse(canCreateTag(inUse, "   "))
        assertTrue(canCreateTag(inUse, "voyag"))
    }
}
