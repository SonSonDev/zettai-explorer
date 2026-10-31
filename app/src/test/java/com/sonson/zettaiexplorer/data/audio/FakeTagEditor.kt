package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTags
import java.io.File

/** Stands for the tagging library in tests: a file's text is a token that stands for the tags it "holds". */
class FakeTagEditor : AudioTagEditor {
    val held = mutableMapOf<String, SongTags>()

    /** The picture each token stands for; absent means none. */
    val covers = mutableMapOf<String, ByteArray>()
    var dropCover = false
    var failWrite = false

    /** Makes the write of the files this says yes to fail (the working copy of one song of a batch, by its name). */
    var failOn: (File) -> Boolean = { false }
    var corruptWrite = false
    private var next = 0

    /** Like the real library, the format is told from the extension. */
    private fun known(file: File) = file.extension.lowercase() in setOf("mp3", "m4a", "flac", "ogg", "wav")

    override suspend fun read(file: File): SongTagRead =
        if (!known(file)) SongTagRead.Failed(SongTagFailure.Unsupported) else held[file.readText()]?.let { SongTagRead.Read(it, covers[file.readText()]) } ?: SongTagRead.Failed(SongTagFailure.Unreadable)

    override suspend fun write(file: File, before: SongTags, after: SongTags, cover: CoverEdit): SongTagWrite {
        if (!known(file)) return SongTagWrite.Failed(SongTagFailure.Unsupported)
        if (failWrite || failOn(file)) return SongTagWrite.Failed(SongTagFailure.CouldNotWrite)
        val token = "written-${next++}"
        held[token] = if (corruptWrite) after.copy(title = "garbled") else after
        val old = covers[file.readText()]
        when (cover) {
            CoverEdit.Keep -> old?.let { covers[token] = it }
            CoverEdit.Remove -> Unit
            is CoverEdit.Replace -> if (!dropCover) covers[token] = cover.jpeg
        }
        file.writeText(token)
        return SongTagWrite.Done
    }
}
