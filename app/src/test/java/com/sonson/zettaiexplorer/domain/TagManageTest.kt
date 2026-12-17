package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TagManageTest {
    private val existing = listOf("artist:Ann-Lee", "artist:Aoi", "parody:demo", "color", "Été")

    @Test
    fun aNewNameIsARenameThatMergesNothing() {
        assertEquals(TagChange("color", "colour", merges = false), planRename(existing, "color", "colour"))
    }

    @Test
    fun aNameInUseIgnoringCaseAndAccentsMergesAndTakesItsSpelling() {
        assertEquals(TagChange("color", "Été", merges = true), planRename(existing, "color", "ete"))
        assertEquals(TagChange("artist:Aoi", "artist:Ann-Lee", merges = true), planRename(existing, "artist:Aoi", "artist:ann-lee"))
    }

    @Test
    fun anEmptyOrUnchangedNameDoesNothing() {
        assertNull(planRename(existing, "color", "  "))
        assertNull(planRename(existing, "color", "#"))
        assertNull(planRename(existing, "color", "color"))
    }

    @Test
    fun theNameIsCleanedLikeATypedTag() {
        assertEquals("big-boss", planRename(existing, "color", " big boss ")?.to)
    }

    @Test
    fun onlyTheSpellingOfATagCanChange() {
        assertEquals(TagChange("Été", "ete", merges = false), planRename(existing, "Été", "ete"))
    }

    @Test
    fun aNamespaceRenameKeepsEachValueAndMergesIntoWhatExists() {
        val all = existing + "author:Aoi"
        val plan = planNamespaceRename(all, "artist", "author")

        assertEquals(
            listOf(TagChange("artist:Ann-Lee", "author:Ann-Lee", merges = false), TagChange("artist:Aoi", "author:Aoi", merges = true)),
            plan,
        )
    }

    @Test
    fun aNamespaceRenameIgnoresTheCaseOfTheOldNamespaceAndCleansTheNewOne() {
        val plan = planNamespaceRename(listOf("Artist:x", "artist:y", "other:z"), "artist", " the:author ")

        assertEquals(listOf("the-author:x", "the-author:y"), plan.map { it.to })
    }

    @Test
    fun aNamespaceRenameToTheSameOrEmptyNameDoesNothing() {
        assertEquals(emptyList<TagChange>(), planNamespaceRename(existing, "artist", "artist"))
        assertEquals(emptyList<TagChange>(), planNamespaceRename(existing, "artist", ":"))
    }

    @Test
    fun aMergeSendsEveryOtherTagToTheTarget() {
        assertEquals(
            listOf(TagChange("a", "b", true), TagChange("c", "b", true)),
            planMerge(listOf("a", "b", "c"), "b"),
        )
    }
}
