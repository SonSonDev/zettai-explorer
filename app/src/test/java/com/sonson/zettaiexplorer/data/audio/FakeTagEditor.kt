package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.domain.SongTags
import java.io.File

/** Stands for the tagging library in tests: a file's text is a token that stands for the tags it "holds". */
class FakeTagEditor : AudioTagEditor {
    val held = mutableMapOf<String, SongTags>()
    var failWrite = false
    var corruptWrite = false
    private var next = 0

    /** Like the real library, the format is told from the extension. */
    private fun known(file: File) = file.extension.lowercase() in setOf("mp3", "m4a", "flac", "ogg", "wav")

    override suspend fun read(file: File): SongTagRead =
        if (!known(file)) SongTagRead.Failed(SongTagFailure.Unsupported) else held[file.readText()]?.let(SongTagRead::Read) ?: SongTagRead.Failed(SongTagFailure.Unreadable)

    override suspend fun write(file: File, before: SongTags, after: SongTags): SongTagWrite {
        if (!known(file)) return SongTagWrite.Failed(SongTagFailure.Unsupported)
        if (failWrite) return SongTagWrite.Failed(SongTagFailure.CouldNotWrite)
        val token = "written-${next++}"
        held[token] = if (corruptWrite) after.copy(title = "garbled") else after
        file.writeText(token)
        return SongTagWrite.Done
    }
}
