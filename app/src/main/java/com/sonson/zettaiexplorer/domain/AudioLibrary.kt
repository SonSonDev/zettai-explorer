package com.sonson.zettaiexplorer.domain

import java.io.File

/** One song as the media index reports it. An empty [artist] or [album] means the file does not say. */
data class IndexedAudio(
    val path: String,
    /** The file name with its extension. */
    val fileName: String,
    /** The title from the tags, else the file name without its extension. */
    val title: String,
    val artist: String,
    val album: String,
    /** The artist of the album when the tags give one (a compilation has many track artists but one album artist). */
    val albumArtist: String,
    val durationMs: Long,
    /** The track number on its disc, 0 when unknown. */
    val trackNumber: Int,
    val sizeBytes: Long,
    val addedMillis: Long,
    /** The media index row id, which is how the picture of the album is asked for; 0 when unknown. */
    val id: Long = 0L,
)

/** The song as a file entry, which is what the player queue is made of. */
fun IndexedAudio.toEntry(): FileEntry = FileEntry(path, fileName, FileType.Audio, sizeBytes, addedMillis)

/** What the library knows of each of [songs], by path: lets a queue started from a folder show real titles too. */
fun audioInfoOf(songs: List<IndexedAudio>): Map<String, TrackInfo> = songs.associate { it.path to TrackInfo(it.title, it.artist, it.album) }

/** The queue for a tap on the song at [index] of [songs] (in the order shown). Null when [index] is out of range. */
fun audioQueueOf(songs: List<IndexedAudio>, index: Int): AudioQueue? =
    if (index in songs.indices) AudioQueue(songs.map { it.toEntry() }, index, audioInfoOf(songs)) else null

/**
 * The songs the player library shows: the indexed audio that is not hidden, still exists on disk ([exists]: the index can lag behind a
 * move or a delete), lies inside one of the [included] folders (any folder when none is chosen) and is not inside an excluded folder.
 * An exclusion only prunes what lies strictly below a chosen folder (the same rule as every scan, see [exclusionsFor]), so a folder
 * chosen on purpose is never emptied by an exclusion above it. Sorted by title, ignoring case and accents.
 */
fun audioLibrary(
    media: List<IndexedAudio>,
    included: Collection<String>,
    excluded: Collection<String>,
    exists: (String) -> Boolean,
): List<IndexedAudio> {
    val chosen = included.map(::File)
    val exclusions = if (chosen.isEmpty()) excluded.toSet() else exclusionsFor(chosen, excluded)
    return media
        .asSequence()
        .filter { song ->
            val file = File(song.path)
            !inHiddenPath(song.path) &&
                (chosen.isEmpty() || chosen.any { file.startsWith(it) }) &&
                !isExcluded(file, exclusions) &&
                exists(song.path)
        }
        .distinctBy { it.path }
        .sortedWith(songOrder)
        .toList()
}

private val songOrder = compareBy<IndexedAudio> { normalize(it.title) }.thenBy { it.path }

/** The library with the vault's songs among the others, in the same order. */
fun withVaultSongs(library: List<IndexedAudio>, vault: List<IndexedAudio>): List<IndexedAudio> =
    if (vault.isEmpty()) library else (library + vault).sortedWith(songOrder)

/** The songs of one album, in the order of the disc: numbered tracks first by number, then the others by title. */
data class AudioAlbum(val name: String, val artist: String, val songs: List<IndexedAudio>) {
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

/** All the songs of one artist, by album then track. */
data class AudioArtist(val name: String, val songs: List<IndexedAudio>) {
    val albumCount: Int get() = songs.map { it.album }.distinct().size
}

/** The songs lying directly in one folder (a sub-folder is a folder of its own). */
data class AudioFolder(val path: String, val songs: List<IndexedAudio>) {
    val name: String get() = path.substringAfterLast('/')
}

private val discOrder = compareBy<IndexedAudio>({ it.trackNumber == 0 }, { it.trackNumber }, { normalize(it.title) }, { it.path })

/** Albums by name; the same album name by two artists gives two albums. Songs with no album tag are grouped under an empty name, last. */
fun audioAlbums(songs: List<IndexedAudio>): List<AudioAlbum> = songs
    .groupBy { it.album to it.albumArtist.ifEmpty { it.artist } }
    .map { (key, group) -> AudioAlbum(key.first, key.second, group.sortedWith(discOrder)) }
    .sortedWith(compareBy<AudioAlbum> { it.name.isEmpty() }.thenBy { normalize(it.name) }.thenBy { normalize(it.artist) })

/** Artists by name; songs with no artist tag are grouped under an empty name, last. */
fun audioArtists(songs: List<IndexedAudio>): List<AudioArtist> = songs
    .groupBy { it.artist }
    .map { (name, group) ->
        AudioArtist(name, group.sortedWith(compareBy<IndexedAudio>({ it.album.isEmpty() }, { normalize(it.album) }).then(discOrder)))
    }
    .sortedWith(compareBy<AudioArtist> { it.name.isEmpty() }.thenBy { normalize(it.name) })

/** Folders by name, then by path; the songs of a folder keep the order of the library (by title). */
fun audioFolders(songs: List<IndexedAudio>): List<AudioFolder> = songs
    .groupBy { folderOf(it.path) }
    .map { (path, group) -> AudioFolder(path, group) }
    .sortedWith(compareBy<AudioFolder> { normalize(it.name) }.thenBy { it.path })

/** What MediaStore stores in an artist or album column when the file has no such tag. */
private const val UnknownTag = "<unknown>"

/**
 * An [IndexedAudio] from the raw columns of the media index: a missing or "<unknown>" tag becomes empty, a missing title falls back to the
 * file name, and the track number loses its disc (Android stores disc 2 track 5 as 2005).
 */
fun indexedAudioOf(
    path: String,
    displayName: String?,
    title: String?,
    artist: String?,
    album: String?,
    albumArtist: String?,
    durationMs: Long,
    track: Int,
    sizeBytes: Long,
    addedSeconds: Long,
    id: Long = 0L,
): IndexedAudio {
    fun tag(value: String?) = value?.trim().orEmpty().takeIf { it != UnknownTag } ?: ""
    val fileName = displayName?.takeIf { it.isNotBlank() } ?: path.substringAfterLast('/')
    return IndexedAudio(
        path = path,
        fileName = fileName,
        title = tag(title).ifEmpty { fileName.substringBeforeLast('.') },
        artist = tag(artist),
        album = tag(album),
        albumArtist = tag(albumArtist),
        durationMs = durationMs.coerceAtLeast(0L),
        trackNumber = (track % 1000).coerceAtLeast(0),
        sizeBytes = sizeBytes,
        addedMillis = addedSeconds * 1000,
        id = id,
    )
}
