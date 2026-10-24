package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TaggedItemsTest {
    private val root = File("storage")

    private fun path(p: String) = File(root, p).path

    private val tags = mapOf(
        path("Trips/a.jpg") to listOf("voyage", "Été"),
        path("Trips/b.jpg") to listOf("archive"),
        path("Trips/.hidden/c.jpg") to listOf("voyage"),
        path("Other/d.jpg") to listOf("voyage"),
    )

    private fun found(text: String, scope: File = root, showHidden: Boolean = false) =
        taggedPaths(tags, SearchQuery.of(text), listOf(scope), showHidden).map { it.removePrefix(root.path + File.separator) }.sorted()

    private fun rel(vararg parts: String) = parts.joinToString(File.separator)

    @Test
    fun aTagQueryKeepsTheItemsCarryingTheTag() = assertEquals(listOf(rel("Other", "d.jpg"), rel("Trips", "a.jpg")), found("#voyage"))

    @Test
    fun theTagMatchIgnoresCaseAndAccents() = assertEquals(listOf(rel("Trips", "a.jpg")), found("#ETE"))

    @Test
    fun severalTagsMustAllBeThere() = assertEquals(listOf(rel("Trips", "a.jpg")), found("#voyage #ete"))

    @Test
    fun wordsStillMatchTheName() = assertEquals(emptyList<String>(), found("#voyage b.jpg"))

    @Test
    fun theSearchStaysUnderItsFolder() = assertEquals(listOf(rel("Trips", "a.jpg")), found("#voyage", scope = File(root, "Trips")))

    @Test
    fun hiddenFoldersNeedTheToggle() {
        assertEquals(listOf(rel("Trips", ".hidden", "c.jpg")), found("#voyage", showHidden = true).filter { ".hidden" in it })
        assertTrue(found("#voyage").none { ".hidden" in it })
    }

    @Test
    fun theFolderItselfIsNotAResult() {
        val folderTagged = mapOf(File(root, "Trips").path to listOf("voyage"))

        assertEquals(emptyList<String>(), taggedPaths(folderTagged, SearchQuery.of("#voyage"), listOf(File(root, "Trips")), false))
    }

    @Test
    fun queryParsingSeparatesWordsFromTags() {
        val query = SearchQuery.of("Holiday #Voyage #")

        assertTrue(query.hasTags)
        assertEquals(listOf("voyage"), query.tags)
        assertTrue(query.matches("holiday.jpg"))
        assertFalse(SearchQuery.of("#voyage").matches("anything")) // tags alone are not a name search
        assertFalse(SearchQuery.of("#").hasTags)
        assertTrue(SearchQuery.of("#").isEmpty)
    }
}
