package com.sonson.zettaiexplorer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioQueueTest {
    private fun entry(name: String, type: FileType = FileType.Audio, missing: Boolean = false) =
        FileEntry("/m/$name", name, type, 1L, 0L, missing)

    @Test
    fun queueIsTheAudioFilesOfTheListStartingAtTheTappedOne() {
        val shown = listOf(entry("a.mp3"), entry("cover.jpg", FileType.Image), entry("b.mp3"), entry("c.mp3"))
        val queue = audioQueue(shown, "/m/b.mp3") { null }!!
        assertEquals(listOf("a.mp3", "b.mp3", "c.mp3"), queue.entries.map { it.name })
        assertEquals(1, queue.startIndex)
    }

    @Test
    fun missingFavouritesAreNotPlayed() {
        val shown = listOf(entry("gone.mp3", missing = true), entry("b.mp3"))
        val queue = audioQueue(shown, "/m/b.mp3") { null }!!
        assertEquals(listOf("b.mp3"), queue.entries.map { it.name })
        assertEquals(0, queue.startIndex)
    }

    @Test
    fun aFileMissingFromTheListPlaysAloneInsteadOfTheFirstTrack() {
        val shown = listOf(entry("a.mp3"), entry("b.mp3"))
        val queue = audioQueue(shown, "/m/new.mp3") { entry("new.mp3") }!!
        assertEquals(listOf("new.mp3"), queue.entries.map { it.name })
    }

    @Test
    fun nothingToPlayGivesNull() {
        assertNull(audioQueue(emptyList(), "/m/a.mp3") { null })
    }
}
