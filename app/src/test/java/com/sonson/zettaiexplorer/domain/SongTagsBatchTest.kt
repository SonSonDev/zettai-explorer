package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTagsBatchTest {
    private val a = SongTags(title = "A", artist = "X", album = "Disque", albumArtist = "Collectif", track = 1, year = 2001, genre = "Rock")
    private val b = a.copy(title = "B", track = 2)

    private fun patch(start: BatchStart, form: BatchForm) = (parseBatchForm(start, form) as BatchParse.Valid).patch

    @Test
    fun valuesTheSongsShareStartFilled() {
        val start = batchStart(listOf(a, b))
        assertEquals(BatchForm("Disque", "Collectif", "2001", "Rock"), start.form)
        assertTrue(start.mixed.isEmpty())
    }

    @Test
    fun valuesThatDifferStartEmptyAndMixed() {
        val start = batchStart(listOf(a, b.copy(album = "Autre", year = 1999, genre = "")))
        assertEquals(BatchForm(albumArtist = "Collectif"), start.form)
        assertEquals(setOf(BatchField.Album, BatchField.Year, BatchField.Genre), start.mixed)
    }

    @Test
    fun aSongWithNoYearMakesTheYearMixedWithOneThatHasOne() {
        assertEquals(setOf(BatchField.Year), batchStart(listOf(a, b.copy(year = null))).mixed)
    }

    @Test
    fun nothingTypedChangesNothing() {
        val start = batchStart(listOf(a, b.copy(album = "Autre")))
        assertTrue(patch(start, start.form).isEmpty)
    }

    @Test
    fun aTypedValueIsSetOnEverySong() {
        val start = batchStart(listOf(a, b.copy(album = "Autre")))
        val p = patch(start, start.form.copy(album = " Nouveau "))
        assertEquals(PatchValue.To("Nouveau"), p.album)
        assertEquals(PatchValue.Keep, p.albumArtist)
        assertEquals("Nouveau", applyPatch(a, p).album)
        assertEquals("Nouveau", applyPatch(b, p).album)
    }

    @Test
    fun emptyingASharedFieldClearsItOnEverySong() {
        val start = batchStart(listOf(a, b))
        val p = patch(start, start.form.copy(genre = "", year = ""))
        assertEquals(PatchValue.To(""), p.genre)
        assertEquals(PatchValue.To(null), p.year)
        assertEquals(SongTags(title = "A", artist = "X", album = "Disque", albumArtist = "Collectif", track = 1), applyPatch(a, p))
    }

    @Test
    fun theFieldsOutsideThePatchKeepEachSongsOwnValues() {
        val start = batchStart(listOf(a, b.copy(genre = "Jazz")))
        val p = patch(start, start.form.copy(year = "2020"))
        assertEquals(b.copy(genre = "Jazz", year = 2020), applyPatch(b.copy(genre = "Jazz"), p))
        assertEquals(a.copy(year = 2020), applyPatch(a, p))
    }

    @Test
    fun aBadYearIsRefused() {
        val start = batchStart(listOf(a, b))
        for (typed in listOf("abc", "0", "12345", "-1")) {
            assertEquals(BatchParse.Invalid(setOf(BatchField.Year)), parseBatchForm(start, start.form.copy(year = typed)))
        }
    }

    @Test
    fun noSongsMeansAnEmptyForm() = assertEquals(BatchStart(BatchForm(), emptySet()), batchStart(emptyList()))
}
