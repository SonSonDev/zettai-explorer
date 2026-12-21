package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicCollectionsTest {
    private val all = listOf(
        ComicCollection(1, "GUNNM", null, listOf("/c/g1.cbz")),
        ComicCollection(2, "Last Order", 1, listOf("/c/lo1.cbz", "/c/g1.cbz")),
        ComicCollection(3, "Mars Chronicle", 1, listOf("/c/mc1.cbz")),
        ComicCollection(4, "Alone", null, emptyList()),
        ComicCollection(5, "Lost", 99, listOf("/c/lost.cbz")),
    )

    @Test
    fun childrenAreSortedAndAnOrphanCountsAsTopLevel() {
        assertEquals(listOf("Alone", "GUNNM", "Lost"), all.childrenOf(null).map { it.name })
        assertEquals(listOf("Last Order", "Mars Chronicle"), all.childrenOf(1).map { it.name })
    }

    @Test
    fun theSubtreeAndTheTrail() {
        assertEquals(setOf(1L, 2L, 3L), all.subtreeIds(1))
        assertEquals(listOf("GUNNM", "Last Order"), all.trail(2).map { it.name })
        assertEquals(emptyList<ComicCollection>(), all.trail(null))
        assertEquals(emptyList<ComicCollection>(), all.trail(42))
    }

    @Test
    fun comicsUnderCountsEachOnceAcrossTheSubtree() {
        assertEquals(setOf("/c/g1.cbz", "/c/lo1.cbz", "/c/mc1.cbz"), all.comicsUnder(1))
    }

    @Test
    fun movingNeverLoops() {
        assertFalse(all.canMove(1, 2))
        assertFalse(all.canMove(1, 1))
        assertTrue(all.canMove(2, null))
        assertTrue(all.canMove(2, 4))
    }

    @Test
    fun siblingNamesIgnoreCaseAndAccents() {
        assertTrue(all.hasSibling(1, "last  order".replace("  ", " ")))
        assertFalse(all.hasSibling(1, "Last Order", except = 2))
        assertFalse(all.hasSibling(null, "Last Order"))
    }

    @Test
    fun uncollectedKeepsTheOrderGiven() {
        assertEquals(listOf("/c/z.cbz", "/c/a.cbz"), all.uncollected(listOf("/c/z.cbz", "/c/g1.cbz", "/c/a.cbz", "/c/lost.cbz")))
    }

    @Test
    fun flattenedListsEachCollectionBeforeWhatIsBelowIt() {
        assertEquals(
            listOf("Alone" to 0, "GUNNM" to 0, "Last Order" to 1, "Mars Chronicle" to 1, "Lost" to 0),
            all.flattened().map { it.first.name to it.second },
        )
        assertEquals(listOf("Alone", "Lost"), all.flattened(skip = 1).map { it.first.name })
    }

    @Test
    fun onlyCollectionsWithAVisibleComicAreShown_andTheOnesTheySitIn() {
        val visible = setOf("/c/lo1.cbz")

        assertEquals(listOf("GUNNM", "Last Order"), all.visibleFor(visible).map { it.name })
        assertEquals(emptyList<String>(), all.visibleFor(emptySet()).map { it.name })
        // A collection holding only comics out of sight is not shown, whatever it is called.
        assertEquals(listOf("Lost"), all.visibleFor(setOf("/c/lost.cbz")).map { it.name })
    }

    @Test
    fun aPositionBeatsTheNameAndACollectionWithoutOneComesLast() {
        val list = listOf(
            ComicCollection(1, "Beta", null, emptyList(), position = 0),
            ComicCollection(2, "Alpha", null, emptyList(), position = 1),
            ComicCollection(3, "Aardvark", null, emptyList()),
        )

        assertEquals(listOf("Beta", "Alpha", "Aardvark"), list.childrenOf(null).map { it.name })
        assertTrue(list.isOrdered(null))
        assertFalse(all.isOrdered(null))
        assertTrue(listOf(ComicCollection(9, "C", null, listOf("/c/a.cbz"), comicsOrdered = true)).isOrdered(9))
    }

    @Test
    fun anItemHopsOverWhatIsOutOfSightAndStopsAtTheEnds() {
        val whole = listOf("a", "hidden", "b", "c")
        val visible = setOf("a", "b", "c")

        assertEquals(listOf("a", "hidden", "c", "b"), whole.nudged("b", up = false, visible = visible))
        assertEquals(listOf("b", "a", "hidden", "c"), whole.nudged("b", up = true, visible = visible))
        assertEquals(whole, whole.nudged("a", up = true, visible = visible))
        assertEquals(whole, whole.nudged("c", up = false, visible = visible))
        assertEquals(whole, whole.nudged("zzz", up = true, visible = visible))
    }
}
