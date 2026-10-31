package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongTagsTest {
    private fun valid(form: SongTagsForm) = (parseSongTagsForm(form) as SongTagsParse.Valid).tags

    @Test
    fun textsAreTrimmed() = assertEquals("Blue", valid(SongTagsForm(title = "  Blue \n")).title)

    @Test
    fun aLongTextIsCutAtTwoHundredCharacters() = assertEquals(200, valid(SongTagsForm(album = "a".repeat(500))).album.length)

    @Test
    fun anEmptyTrackAndYearMeanNotSet() {
        val tags = valid(SongTagsForm())
        assertNull(tags.track)
        assertNull(tags.year)
    }

    @Test
    fun digitsMakeATrackAndAYear() {
        val tags = valid(SongTagsForm(track = " 7 ", year = "1999"))
        assertEquals(7, tags.track)
        assertEquals(1999, tags.year)
    }

    @Test
    fun badNumbersAreAllReportedTogether() {
        val result = parseSongTagsForm(SongTagsForm(track = "3/12", year = "abc"))
        assertEquals(SongTagsParse.Invalid(setOf(SongTagField.Track, SongTagField.Year)), result)
    }

    @Test
    fun zeroNegativeAndTooLongNumbersAreRefused() {
        for (typed in listOf("0", "-1", "12345", "1.5", "+3")) {
            assertTrue(typed, parseSongTagsForm(SongTagsForm(track = typed)) is SongTagsParse.Invalid)
        }
    }

    @Test
    fun theFormShowsWhatIsStored() {
        val tags = SongTags(title = "A", artist = "B", album = "C", albumArtist = "D", track = 4, year = 2020, genre = "Jazz")
        assertEquals(tags, valid(tags.toForm()))
        assertEquals("", SongTags().toForm().track)
    }

    @Test
    fun aStoredTrackOrYearKeepsOnlyItsLeadingNumber() {
        assertEquals(3, leadingNumber("3/12"))
        assertEquals(2001, leadingNumber("2001-05-17"))
        assertEquals(5, leadingNumber(" 5 "))
        assertNull(leadingNumber(null))
        assertNull(leadingNumber(""))
        assertNull(leadingNumber("abc"))
        assertNull(leadingNumber("0"))
        assertNull(leadingNumber("99999999999"))
    }

    @Test
    fun onlyTheFieldsThatDifferAreChanged() {
        val before = SongTags(title = "A", artist = "B", track = 1, year = 2001)
        assertEquals(emptySet<SongTagField>(), changedSongFields(before, before))
        assertEquals(
            setOf(SongTagField.Title, SongTagField.Year),
            changedSongFields(before, before.copy(title = "Z", year = null)),
        )
    }
}
