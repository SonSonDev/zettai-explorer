package com.sonson.zettaiexplorer.domain

/** The fields of an audio file's own metadata that the app edits (not the app's "#tags", see [cleanTagName]). A blank text means "not set". */
data class SongTags(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    /** The track number on its disc, null when not set. */
    val track: Int? = null,
    val year: Int? = null,
    val genre: String = "",
)

/** The fields of [SongTags], in the form's order. */
enum class SongTagField { Title, Artist, Album, AlbumArtist, Track, Year, Genre }

/** The form as typed: every field is text until [parseSongTagsForm] checks it. */
data class SongTagsForm(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val track: String = "",
    val year: String = "",
    val genre: String = "",
)

sealed interface SongTagsParse {
    data class Valid(val tags: SongTags) : SongTagsParse
    data class Invalid(val fields: Set<SongTagField>) : SongTagsParse
}

private const val MaxTextLength = 200
private const val MaxTrack = 9_999
private const val MaxYear = 9_999

fun SongTags.toForm(): SongTagsForm = SongTagsForm(title, artist, album, albumArtist, track?.toString().orEmpty(), year?.toString().orEmpty(), genre)

/**
 * Checks what was typed. Texts are trimmed and cut at 200 characters; a track or a year is empty (not set) or whole digits, a track from 1
 * to 9999 and a year from 1 to 9999. The fields that fail are all reported at once so the form can mark them together.
 */
fun parseSongTagsForm(form: SongTagsForm): SongTagsParse {
    val track = optionalNumber(form.track, MaxTrack)
    val year = optionalNumber(form.year, MaxYear)
    val wrong = buildSet {
        if (track is Number.Bad) add(SongTagField.Track)
        if (year is Number.Bad) add(SongTagField.Year)
    }
    if (wrong.isNotEmpty()) return SongTagsParse.Invalid(wrong)
    return SongTagsParse.Valid(
        SongTags(
            title = clean(form.title),
            artist = clean(form.artist),
            album = clean(form.album),
            albumArtist = clean(form.albumArtist),
            track = (track as Number.Value).value,
            year = (year as Number.Value).value,
            genre = clean(form.genre),
        ),
    )
}

private fun clean(typed: String): String = typed.trim().take(MaxTextLength).trim()

private sealed interface Number {
    data class Value(val value: Int?) : Number
    data object Bad : Number
}

private fun optionalNumber(typed: String, max: Int): Number {
    val text = typed.trim()
    if (text.isEmpty()) return Number.Value(null)
    if (text.length > 4 || !text.all { it in '0'..'9' }) return Number.Bad
    val value = text.toInt()
    return if (value in 1..max) Number.Value(value) else Number.Bad
}

/**
 * The number at the start of a stored track or year ("3/12" gives 3, "2001-05-17" gives 2001), null when there is none or it is 0. Files
 * keep a track as "3/12" and a year as a full date, so a value read back from one is not always plain digits.
 */
fun leadingNumber(stored: String?): Int? =
    stored?.trim()?.takeWhile { it in '0'..'9' }?.takeIf { it.isNotEmpty() && it.length <= 9 }?.toInt()?.takeIf { it > 0 }

/**
 * The fields of [after] that differ from [before]. The writer touches only these, so editing a title never rewrites a year the file
 * keeps as a full date, or a track it keeps as "3/12".
 */
fun changedSongFields(before: SongTags, after: SongTags): Set<SongTagField> = buildSet {
    if (before.title != after.title) add(SongTagField.Title)
    if (before.artist != after.artist) add(SongTagField.Artist)
    if (before.album != after.album) add(SongTagField.Album)
    if (before.albumArtist != after.albumArtist) add(SongTagField.AlbumArtist)
    if (before.track != after.track) add(SongTagField.Track)
    if (before.year != after.year) add(SongTagField.Year)
    if (before.genre != after.genre) add(SongTagField.Genre)
}
