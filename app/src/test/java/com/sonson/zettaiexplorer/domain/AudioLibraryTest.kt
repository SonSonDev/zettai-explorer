package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioLibraryTest {
    private fun song(
        path: String,
        title: String = path.substringAfterLast('/').substringBeforeLast('.'),
        artist: String = "",
        album: String = "",
        albumArtist: String = "",
        track: Int = 0,
        durationMs: Long = 1_000,
    ) = IndexedAudio(path, path.substringAfterLast('/'), title, artist, album, albumArtist, durationMs, track, 10, 5)

    private val everything = { _: String -> true }

    private fun library(media: List<IndexedAudio>, included: List<String> = emptyList(), excluded: List<String> = emptyList()) =
        audioLibrary(media, included, excluded, everything).map { it.path }

    @Test
    fun withNoFolderChosenEverythingIsReadExceptWhatIsExcluded() {
        val media = listOf(song("/s/Music/a.mp3"), song("/s/Podcasts/b.mp3"), song("/s/Music/Old/c.mp3"))

        assertEquals(listOf("/s/Music/a.mp3", "/s/Podcasts/b.mp3"), library(media, excluded = listOf("/s/Music/Old")))
    }

    @Test
    fun chosenFoldersAreTheOnlyOnesRead() {
        val media = listOf(song("/s/Music/a.mp3"), song("/s/Podcasts/b.mp3"), song("/s/Music/Jazz/c.mp3"), song("/s/MusicBox/d.mp3"))

        assertEquals(listOf("/s/Music/a.mp3", "/s/Music/Jazz/c.mp3"), library(media, included = listOf("/s/Music")))
    }

    @Test
    fun anExclusionBelowAChosenFolderStillApplies() {
        val media = listOf(song("/s/Music/a.mp3"), song("/s/Music/Jazz/c.mp3"))

        assertEquals(listOf("/s/Music/a.mp3"), library(media, included = listOf("/s/Music"), excluded = listOf("/s/Music/Jazz")))
    }

    @Test
    fun aFolderChosenOnPurposeIsNotEmptiedByAnExclusionAboveIt() {
        val media = listOf(song("/s/Music/Jazz/c.mp3"), song("/s/Music/b.mp3"))

        assertEquals(listOf("/s/Music/Jazz/c.mp3"), library(media, included = listOf("/s/Music/Jazz"), excluded = listOf("/s/Music")))
    }

    @Test
    fun hiddenFilesAndMissingFilesAndDuplicatesAreLeftOut() {
        val media = listOf(
            song("/s/Music/a.mp3"), song("/s/Music/a.mp3"), song("/s/.trash/1/b.mp3"), song("/s/Music/.hidden/c.mp3"), song("/s/Music/gone.mp3"),
        )

        val result = audioLibrary(media, emptyList(), emptyList()) { it != "/s/Music/gone.mp3" }

        assertEquals(listOf("/s/Music/a.mp3"), result.map { it.path })
    }

    @Test
    fun songsAreSortedByTitleIgnoringCaseAndAccents() {
        val media = listOf(song("/s/1.mp3", title = "zèbre"), song("/s/2.mp3", title = "Été"), song("/s/3.mp3", title = "alpha"), song("/s/4.mp3", title = "Zulu"))

        assertEquals(listOf("alpha", "Été", "zèbre", "Zulu"), audioLibrary(media, emptyList(), emptyList(), everything).map { it.title })
    }

    @Test
    fun anAlbumListsItsTracksInDiscOrderWithTheUnnumberedLast() {
        val songs = listOf(
            song("/s/c.mp3", title = "Gamma", album = "LP", artist = "X", track = 3),
            song("/s/z.mp3", title = "Zed", album = "LP", artist = "X"),
            song("/s/a.mp3", title = "Alpha", album = "LP", artist = "X", track = 1),
            song("/s/b.mp3", title = "Beta", album = "LP", artist = "X"),
        )

        val album = audioAlbums(songs).single()

        assertEquals(listOf("Alpha", "Gamma", "Beta", "Zed"), album.songs.map { it.title })
        assertEquals(4_000L, album.durationMs)
    }

    @Test
    fun theSameAlbumNameByTwoArtistsIsTwoAlbumsButACompilationStaysOne() {
        val songs = listOf(
            song("/s/1.mp3", album = "Greatest Hits", artist = "A"),
            song("/s/2.mp3", album = "Greatest Hits", artist = "B"),
            song("/s/3.mp3", album = "Mix", artist = "A", albumArtist = "Various"),
            song("/s/4.mp3", album = "Mix", artist = "B", albumArtist = "Various"),
        )

        val albums = audioAlbums(songs)

        assertEquals(listOf("Greatest Hits" to "A", "Greatest Hits" to "B", "Mix" to "Various"), albums.map { it.name to it.artist })
        assertEquals(2, albums.last().songs.size)
    }

    @Test
    fun songsWithoutAnAlbumOrAnArtistAreGroupedLast() {
        val songs = listOf(song("/s/1.mp3"), song("/s/2.mp3", album = "Zed", artist = "Zoe"), song("/s/3.mp3", album = "Alpha", artist = "Abe"))

        assertEquals(listOf("Alpha", "Zed", ""), audioAlbums(songs).map { it.name })
        assertEquals(listOf("Abe", "Zoe", ""), audioArtists(songs).map { it.name })
    }

    @Test
    fun anArtistCountsItsAlbumsAndListsSongsByAlbumThenTrack() {
        val songs = listOf(
            song("/s/1.mp3", title = "b2", artist = "A", album = "Two", track = 2),
            song("/s/2.mp3", title = "a1", artist = "A", album = "One", track = 1),
            song("/s/3.mp3", title = "b1", artist = "A", album = "Two", track = 1),
        )

        val artist = audioArtists(songs).single()

        assertEquals(2, artist.albumCount)
        assertEquals(listOf("a1", "b1", "b2"), artist.songs.map { it.title })
    }

    @Test
    fun foldersHoldOnlyTheirOwnSongs() {
        val songs = listOf(song("/s/Music/a.mp3"), song("/s/Music/Jazz/b.mp3"), song("/s/Music/Jazz/c.mp3"))

        val folders = audioFolders(songs)

        assertEquals(listOf("Jazz" to 2, "Music" to 1), folders.map { it.name to it.songs.size })
    }

    @Test
    fun aTapStartsTheQueueOfTheListShownAtThatSong() {
        val songs = listOf(song("/s/a.mp3"), song("/s/b.mp3"), song("/s/c.mp3"))

        val queue = audioQueueOf(songs, 1)

        assertEquals(listOf("/s/a.mp3", "/s/b.mp3", "/s/c.mp3"), queue?.entries?.map { it.path })
        assertEquals(1, queue?.startIndex)
        assertEquals(FileType.Audio, queue?.entries?.first()?.type)
        assertNull(audioQueueOf(songs, 3))
    }

    @Test
    fun theQueueCarriesTheTitleArtistAndAlbumOfEverySong() {
        val songs = listOf(song("/s/01.mp3", title = "Gymnopedie", artist = "Satie", album = "Piano"))

        assertEquals(TrackInfo("Gymnopedie", "Satie", "Piano"), audioQueueOf(songs, 0)?.info?.get("/s/01.mp3"))
    }

    @Test
    fun theIndexUnknownMarkerAndAMissingTitleAreCleanedUp() {
        val song = indexedAudioOf("/s/Music/My Song.mp3", "My Song.mp3", " ", "<unknown>", "Album", null, 61_000, 2005, 9, 7)

        assertEquals("My Song", song.title)
        assertEquals("", song.artist)
        assertEquals("Album", song.album)
        assertEquals("", song.albumArtist)
        assertEquals(5, song.trackNumber)
        assertEquals(7_000L, song.addedMillis)
    }
}
