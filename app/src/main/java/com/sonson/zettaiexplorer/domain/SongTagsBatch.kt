package com.sonson.zettaiexplorer.domain

/** The fields a batch edit can set on every song at once. Title, artist and track belong to one song, so they are not here. */
enum class BatchField { Album, AlbumArtist, Year, Genre }

/** The batch form as typed. */
data class BatchForm(
    val album: String = "",
    val albumArtist: String = "",
    val year: String = "",
    val genre: String = "",
)

/**
 * What the batch form starts with: for each field the value every song shares, or an empty text with the field in [mixed] when the songs
 * differ (the screen then says "different values" instead of showing one).
 */
data class BatchStart(val form: BatchForm, val mixed: Set<BatchField>)

/** One field of a [SongTagsPatch]: leave the songs' own value, or set [To] for every song (an empty text or null clears it). */
sealed interface PatchValue<out T> {
    data object Keep : PatchValue<Nothing>
    data class To<T>(val value: T) : PatchValue<T>
}

/** What a batch edit does to each song's tags. */
data class SongTagsPatch(
    val album: PatchValue<String> = PatchValue.Keep,
    val albumArtist: PatchValue<String> = PatchValue.Keep,
    val year: PatchValue<Int?> = PatchValue.Keep,
    val genre: PatchValue<String> = PatchValue.Keep,
) {
    val isEmpty: Boolean
        get() = album == PatchValue.Keep && albumArtist == PatchValue.Keep && year == PatchValue.Keep && genre == PatchValue.Keep
}

sealed interface BatchParse {
    data class Valid(val patch: SongTagsPatch) : BatchParse
    data class Invalid(val fields: Set<BatchField>) : BatchParse
}

/** The common values of [songs]: a field whose value is the same on every song starts filled, any other starts empty and is marked mixed. */
fun batchStart(songs: List<SongTags>): BatchStart {
    if (songs.isEmpty()) return BatchStart(BatchForm(), emptySet())
    fun <T> common(pick: (SongTags) -> T): T? = pick(songs.first()).takeIf { value -> songs.all { pick(it) == value } }
    val album = common { it.album }
    val albumArtist = common { it.albumArtist }
    val year = songs.map { it.year }.distinct().singleOrNull()
    val genre = common { it.genre }
    val mixed = buildSet {
        if (album == null) add(BatchField.Album)
        if (albumArtist == null) add(BatchField.AlbumArtist)
        if (songs.map { it.year }.distinct().size > 1) add(BatchField.Year)
        if (genre == null) add(BatchField.Genre)
    }
    return BatchStart(BatchForm(album.orEmpty(), albumArtist.orEmpty(), year?.toString().orEmpty(), genre.orEmpty()), mixed)
}

/**
 * Turns the typed [form] into a patch against what it [start]ed with: a field whose text is the one it started with stays untouched
 * (so a mixed field left empty keeps each song's own value), any other field is set on every song, an emptied one clears it. The year
 * is checked like in the single form; the failing fields are reported together.
 */
fun parseBatchForm(start: BatchStart, form: BatchForm): BatchParse {
    fun text(typed: String, initial: String): PatchValue<String> {
        val clean = typed.trim().take(200).trim()
        return if (clean == initial.trim()) PatchValue.Keep else PatchValue.To(clean)
    }
    val yearTyped = form.year.trim()
    val year: PatchValue<Int?> = when {
        yearTyped == start.form.year.trim() -> PatchValue.Keep
        yearTyped.isEmpty() -> PatchValue.To(null)
        else -> yearTyped.takeIf { it.length <= 4 && it.all { c -> c in '0'..'9' } }?.toInt()?.takeIf { it in 1..9_999 }
            ?.let { PatchValue.To(it) } ?: return BatchParse.Invalid(setOf(BatchField.Year))
    }
    return BatchParse.Valid(
        SongTagsPatch(
            album = text(form.album, start.form.album),
            albumArtist = text(form.albumArtist, start.form.albumArtist),
            year = year,
            genre = text(form.genre, start.form.genre),
        ),
    )
}

/** [tags] with the [patch] applied: the fields it leaves alone are the song's own. */
fun applyPatch(tags: SongTags, patch: SongTagsPatch): SongTags = tags.copy(
    album = (patch.album as? PatchValue.To)?.value ?: tags.album,
    albumArtist = (patch.albumArtist as? PatchValue.To)?.value ?: tags.albumArtist,
    year = if (patch.year is PatchValue.To) patch.year.value else tags.year,
    genre = (patch.genre as? PatchValue.To)?.value ?: tags.genre,
)
