package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ComicSpreadsTest {
    private val portrait = 0.7f
    private val wide = 1.4f

    private fun screens(count: Int, aspects: Map<Int, Float> = emptyMap(), firstAlone: Boolean = true, alone: Set<Int> = emptySet()) =
        comicScreens(count, aspects, firstAlone, alone)

    @Test
    fun `the cover stands alone then pages face each other two by two`() {
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3, 4), listOf(5)), screens(6))
    }

    @Test
    fun `without a lone cover the pairs start at the first page`() {
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), screens(4, firstAlone = false))
    }

    @Test
    fun `a spread fills a screen and the pairing goes on as in the book`() {
        val aspects = mapOf(3 to wide)
        assertEquals(listOf(listOf(0), listOf(1, 2), listOf(3), listOf(4, 5), listOf(6)), screens(7, aspects))
    }

    @Test
    fun `a spread that breaks a pair leaves the page before it alone`() {
        val aspects = mapOf(2 to wide)
        assertEquals(listOf(listOf(0), listOf(1), listOf(2), listOf(3, 4)), screens(5, aspects))
    }

    @Test
    fun `a page marked alone breaks the pair and shifts what follows`() {
        assertEquals(listOf(listOf(0), listOf(1), listOf(2, 3), listOf(4, 5)), screens(6, alone = setOf(1)))
    }

    @Test
    fun `a page of unknown shape counts as a portrait page`() {
        assertEquals(screens(5), screens(5, mapOf(2 to portrait)))
    }

    @Test
    fun `every page is shown exactly once, in order`() {
        val aspects = mapOf(4 to wide, 9 to wide, 10 to wide)
        assertEquals((0 until 14).toList(), screens(14, aspects, alone = setOf(6)).flatten())
    }

    @Test
    fun `no pages gives no screens and the screen of a page is found`() {
        assertEquals(emptyList<List<Int>>(), screens(0))
        assertEquals(3, screenIndexOf(screens(7), 5))
    }

    @Test
    fun `the double layout needs the paged scroll and the double choice`() {
        assertEquals(ComicLayout.Double, comicLayout(ComicScroll.Paged, ComicLandscape.SameAsPortrait, false, ComicPages.Double))
        assertEquals(ComicLayout.Vertical, comicLayout(ComicScroll.Vertical, ComicLandscape.SameAsPortrait, false, ComicPages.Double))
        assertEquals(ComicLayout.Sideways, comicLayout(ComicScroll.Paged, ComicLandscape.Strip, true, ComicPages.Double))
    }

    @Test
    fun `stand-alone pages are stored, newest first, and an empty set forgets the comic`() {
        val stored = encodeLonePages(withLonePages(withLonePages(emptyList(), "/a.cbz", setOf(5, 2)), "/b.cbz", setOf(1)))
        assertEquals(listOf("/b.cbz" to setOf(1), "/a.cbz" to setOf(2, 5)), decodeLonePages(stored))
        assertEquals(listOf("/a.cbz" to setOf(2, 5)), withLonePages(decodeLonePages(stored), "/b.cbz", emptySet()))
    }

    @Test
    fun `the store keeps only the newest comics and ignores damaged lines`() {
        var list = emptyList<Pair<String, Set<Int>>>()
        repeat(MaxLoneComics + 3) { list = withLonePages(list, "/c$it.cbz", setOf(1)) }
        assertEquals(MaxLoneComics, list.size)
        assertEquals("/c${MaxLoneComics + 2}.cbz", list.first().first)
        assertEquals(listOf("/ok.cbz" to setOf(3)), decodeLonePages("junk\n\t/x\nx,y\t/y\n3\t/ok.cbz"))
    }
}

class PartnerlessPagesTest {
    private fun partnerless(count: Int, aspects: Map<Int, Float> = emptyMap(), firstAlone: Boolean = true, alone: Set<Int> = emptySet()) =
        partnerlessPages(comicScreens(count, aspects, firstAlone, alone), aspects, firstAlone, alone)

    @Test
    fun `twelve pages with the cover alone leave the last page without a partner`() {
        assertEquals(setOf(11), partnerless(12))
    }

    @Test
    fun `an odd number of pages after the cover pairs up to the end`() {
        assertEquals(emptySet<Int>(), partnerless(11))
    }

    @Test
    fun `without a lone cover twelve pages pair up completely`() {
        assertEquals(emptySet<Int>(), partnerless(12, firstAlone = false))
    }

    @Test
    fun `the cover, a spread and a marked page stand alone by nature, not for lack of a partner`() {
        // 0 cover, 1-2 pair, 3 spread, 4 marked alone, 5-6 pair.
        assertEquals(emptySet<Int>(), partnerless(7, aspects = mapOf(3 to 1.4f), alone = setOf(4)))
    }

    @Test
    fun `a page followed by a spread has no partner`() {
        // 0 cover, 1-2 pair, 3 then the spread 4: page 3 is left over.
        assertEquals(setOf(3), partnerless(5, aspects = mapOf(4 to 1.4f)))
    }

    @Test
    fun `a book puts a page without a partner where a pair starts`() {
        assertEquals(false, loneOnRight(ComicSide.Natural, rightToLeft = false, partnerless = true))
        assertEquals(true, loneOnRight(ComicSide.Natural, rightToLeft = true, partnerless = true))
        // A side chosen by the reader always wins.
        assertEquals(true, loneOnRight(ComicSide.Right, rightToLeft = false, partnerless = true))
    }
}

class ComicOverridesTest {
    @org.junit.Test
    fun `a page alone follows the turn's side unless the comic chose one`() {
        org.junit.Assert.assertTrue(loneOnRight(ComicSide.Natural, rightToLeft = false))
        org.junit.Assert.assertFalse(loneOnRight(ComicSide.Natural, rightToLeft = true))
        org.junit.Assert.assertFalse(loneOnRight(ComicSide.Left, rightToLeft = false))
        org.junit.Assert.assertTrue(loneOnRight(ComicSide.Right, rightToLeft = true))
    }

    @org.junit.Test
    fun `fillings round trip, newest first, and the default is not kept`() {
        val a = ComicOverrides(ComicSide.Left, ComicFill.Black)
        val b = ComicOverrides(ComicSide.Natural, ComicFill.Paper)
        var list = withOverrides(emptyList(), "/x/a.cbz", a)
        list = withOverrides(list, "/x/b.cbz", b)
        org.junit.Assert.assertEquals(listOf("/x/b.cbz" to b, "/x/a.cbz" to a), decodeOverrides(encodeOverrides(list)))
        list = withOverrides(list, "/x/a.cbz", ComicOverrides())
        org.junit.Assert.assertEquals(listOf("/x/b.cbz" to b), list)
    }

    @org.junit.Test
    fun `a page can lie on a side of its own and the others follow the comic`() {
        val f = ComicOverrides(ComicSide.Left).withPageSide(6, ComicSide.Right).withPageSide(9, ComicSide.Natural)
        org.junit.Assert.assertEquals(ComicSide.Right, f.sideOf(6))
        org.junit.Assert.assertEquals(ComicSide.Left, f.sideOf(9))
        org.junit.Assert.assertEquals(listOf("/x/a.cbz" to f), decodeOverrides(encodeOverrides(listOf("/x/a.cbz" to f))))
        org.junit.Assert.assertTrue(f.withPageSide(6, ComicSide.Natural).copy(side = ComicSide.Natural).isDefault)
    }

    @org.junit.Test
    fun `a stored line with unknown words reads as the default or is dropped`() {
        org.junit.Assert.assertEquals(emptyList<Any>(), decodeOverrides("Zzz,Nope\t/x/a.cbz\nbad"))
    }
}
