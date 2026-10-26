package com.sonson.zettaiexplorer.domain

/** What the audio player is asked to play: [entries] in order, starting at [startIndex]. */
data class AudioQueue(val entries: List<FileEntry>, val startIndex: Int)

/**
 * The queue for a tap on the audio file at [path]: the audio files of [shown] (the list the user tapped in, in list order), starting
 * at that file. A path missing from the list (it was renamed or moved after the list was read) plays alone ([alone] reads it, null when
 * it is gone) rather than starting the first track of the list. Null when there is nothing to play.
 */
fun audioQueue(shown: List<FileEntry>, path: String, alone: () -> FileEntry?): AudioQueue? {
    val audio = shown.filter { it.type == FileType.Audio && !it.missing }
    val index = audio.indexOfFirst { it.path == path }
    if (index >= 0) return AudioQueue(audio, index)
    return alone()?.let { AudioQueue(listOf(it), 0) }
}
