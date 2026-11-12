package com.sonson.zettaiexplorer.data.text

import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** The line break a file uses; an edited text is written back with it. */
enum class LineBreak(val chars: String) { Lf("\n"), CrLf("\r\n"), Cr("\r") }

/** A whole text file ready to edit: [text] has only `\n` breaks, [charset] and [lineBreak] say how it goes back to disk. */
data class EditableText(val text: String, val charset: Charset, val lineBreak: LineBreak)

sealed interface TextLoad {
    data class Loaded(val doc: EditableText) : TextLoad
    /** Over [MaxPreviewBytes]: the viewer shows only the start, so rewriting it would cut the end. */
    data object TooBig : TextLoad
    data object Binary : TextLoad
    data object Unreadable : TextLoad
}

enum class TextSaveFailure { Missing, CouldNotWrite, NotEncodable, NotVerified, CouldNotTrash }

sealed interface TextSave {
    data object Saved : TextSave
    data class Failed(val reason: TextSaveFailure) : TextSave
}

/**
 * Edits a plain text file without ever writing into the original: the new content goes to a hidden ".part" file next to it, is read back
 * and compared, and only then does the old file go to the trash (restorable) and the copy take its name. A failure before that point
 * leaves the original untouched; a failure after the old file left brings it back. Same rule as the song tags.
 */
class TextFileEditor(
    private val io: CoroutineDispatcher,
    private val files: FileOperations,
) {
    suspend fun load(path: String): TextLoad = withContext(io) { loadText(File(path)) }

    suspend fun save(path: String, doc: EditableText, newText: String): TextSave {
        val original = File(path)
        if (!original.isFile) return TextSave.Failed(TextSaveFailure.Missing)
        val bytes = encode(newText, doc) ?: return TextSave.Failed(TextSaveFailure.NotEncodable)
        return withContext(io) {
            val part = File(original.parentFile, ".${original.name}.part")
            try {
                try {
                    part.writeBytes(bytes)
                } catch (_: IOException) {
                    return@withContext TextSave.Failed(TextSaveFailure.CouldNotWrite)
                }
                val back = try {
                    part.readBytes()
                } catch (_: IOException) {
                    return@withContext TextSave.Failed(TextSaveFailure.NotVerified)
                }
                if (!back.contentEquals(bytes)) return@withContext TextSave.Failed(TextSaveFailure.NotVerified)
                swap(original, part)
            } finally {
                part.delete()
            }
        }
    }

    private suspend fun swap(original: File, part: File): TextSave = withContext(NonCancellable) {
        // An empty file (a new one) holds nothing worth keeping: a trashed empty file would only be noise.
        if (original.length() == 0L) {
            return@withContext if (part.renameTo(original)) TextSave.Saved else TextSave.Failed(TextSaveFailure.CouldNotWrite)
        }
        val trashed = files.delete(listOf(original.path))
        if (trashed.isEmpty()) return@withContext TextSave.Failed(TextSaveFailure.CouldNotTrash)
        if (!part.renameTo(original)) {
            files.restore(trashed)
            return@withContext TextSave.Failed(TextSaveFailure.CouldNotWrite)
        }
        TextSave.Saved
    }
}

/** Reads the whole of [file] for editing; refuses what the viewer would show cut or as noise. */
internal fun loadText(file: File): TextLoad {
    if (file.length() > MaxPreviewBytes) return TextLoad.TooBig
    val bytes = try {
        file.readBytes()
    } catch (_: IOException) {
        return TextLoad.Unreadable
    }
    return decodeEditable(bytes)
}

internal fun decodeEditable(bytes: ByteArray): TextLoad {
    if (bytes.take(8 * 1024).any { it == 0.toByte() }) return TextLoad.Binary
    val utf8 = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: CharacterCodingException) {
        null
    }
    val charset = if (utf8 != null) Charsets.UTF_8 else Charsets.ISO_8859_1
    val raw = utf8 ?: String(bytes, Charsets.ISO_8859_1)
    val lineBreak = firstLineBreak(raw)
    return TextLoad.Loaded(EditableText(raw.replace("\r\n", "\n").replace('\r', '\n'), charset, lineBreak))
}

/** The break of the first line; a file with none uses `\n`. A file that mixes breaks is written back with this one. */
internal fun firstLineBreak(raw: String): LineBreak {
    val i = raw.indexOfFirst { it == '\n' || it == '\r' }
    return when {
        i < 0 -> LineBreak.Lf
        raw[i] == '\n' -> LineBreak.Lf
        raw.getOrNull(i + 1) == '\n' -> LineBreak.CrLf
        else -> LineBreak.Cr
    }
}

/** The bytes of [text] in the file's own charset and line break; null when a Latin-1 file got a character it cannot hold. */
internal fun encode(text: String, doc: EditableText): ByteArray? {
    val withBreaks = if (doc.lineBreak == LineBreak.Lf) text else text.replace("\n", doc.lineBreak.chars)
    if (!doc.charset.newEncoder().canEncode(withBreaks)) return null
    return withBreaks.toByteArray(doc.charset)
}
