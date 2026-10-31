package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import com.sonson.zettaiexplorer.domain.SongTags
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

sealed interface SongTagSave {
    data object Saved : SongTagSave
    data class Failed(val reason: SongTagFailure) : SongTagSave
}

/**
 * Changes the tags of a song without ever writing into the original: the file is copied next to itself under a hidden ".part" name (the
 * extension stays last, because the tagging library tells the format from it), the
 * copy is written, read back and compared with what was asked, and only then does the old file go to the trash (so it can be restored,
 * like a "Replace" paste) and the copy take its name. Any failure before that point leaves the original exactly as it was; a failure
 * after the old file left brings it back.
 */
class SongTagUpdater(
    private val io: CoroutineDispatcher,
    private val editor: AudioTagEditor,
    private val files: FileOperations,
    /** Told the path once the new file is in place, so the media index (the library) reads its new tags. */
    private val rescan: suspend (String) -> Unit,
) {
    /** The hidden working copy of [original]: ".song.part.mp3" for "song.mp3". */
    private fun partOf(original: File): File =
        File(original.parentFile, ".${original.nameWithoutExtension}.part.${original.extension}")

    suspend fun load(path: String): SongTagRead {
        val file = File(path)
        if (!file.isFile) return SongTagRead.Failed(SongTagFailure.Missing)
        return editor.read(file)
    }

    suspend fun save(path: String, before: SongTags, after: SongTags): SongTagSave {
        val original = File(path)
        if (!original.isFile) return SongTagSave.Failed(SongTagFailure.Missing)
        if (before == after) return SongTagSave.Saved
        // Once the old file has left, finishing is more important than a cancelled screen: a half-done swap would lose the song's name.
        return withContext(io) {
            val part = partOf(original)
            try {
                prepare(original, part, before, after)?.let { return@withContext SongTagSave.Failed(it) }
                swap(original, part)
            } finally {
                part.delete()
            }
        }
    }

    /** Writes the tags on [part], a copy of [original], and checks them. Returns the reason it cannot be used, null when it is good. */
    private suspend fun prepare(original: File, part: File, before: SongTags, after: SongTags): SongTagFailure? {
        try {
            Files.copy(original.toPath(), part.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: IOException) {
            return SongTagFailure.CouldNotWrite
        }
        when (val written = editor.write(part, before, after)) {
            is SongTagWrite.Failed -> return written.reason
            SongTagWrite.Done -> Unit
        }
        val back = editor.read(part)
        if (back !is SongTagRead.Read || back.tags != after || part.length() == 0L) return SongTagFailure.NotVerified
        return null
    }

    private suspend fun swap(original: File, part: File): SongTagSave = withContext(NonCancellable) {
        val trashed = files.delete(listOf(original.path))
        if (trashed.isEmpty()) return@withContext SongTagSave.Failed(SongTagFailure.CouldNotTrash)
        if (!part.renameTo(original)) {
            files.restore(trashed)
            return@withContext SongTagSave.Failed(SongTagFailure.CouldNotWrite)
        }
        rescan(original.path)
        SongTagSave.Saved
    }
}
