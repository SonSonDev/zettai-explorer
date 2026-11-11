package com.sonson.zettaiexplorer.data.text

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/** How much of a file the text viewer reads: a screenful of lines never needs more, and a log of gigabytes must not fill the memory. */
const val MaxPreviewBytes = 1L * 1024 * 1024

/** A line longer than this is cut into pieces for display: one huge line (minified JSON) would otherwise be one enormous text layout. */
private const val MaxLineChars = 4000

/** Looking for a zero byte in this many bytes tells text from a binary file. */
private const val BinarySampleBytes = 8 * 1024

sealed interface TextPreview {
    /** [lines] of the start of the file; [truncated] when the file goes on past what was read; [totalBytes] is its real size. */
    data class Lines(val lines: List<String>, val truncated: Boolean, val totalBytes: Long, val latin1: Boolean) : TextPreview

    /** A zero byte was found: this is not text, so showing it would only be noise. */
    data object Binary : TextPreview

    data object Unreadable : TextPreview
}

/**
 * Reads the first [maxBytes] of [file] as text. UTF-8 when the bytes are valid UTF-8, else Latin-1 (never replacement characters). A
 * multi-byte character cut by the limit is dropped rather than turning the file into Latin-1. Lines end with `\n`, `\r\n` or `\r`.
 */
fun readTextPreview(file: File, maxBytes: Long = MaxPreviewBytes): TextPreview {
    val total = file.length()
    val bytes = try {
        file.inputStream().use { it.readNBytes(maxBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }
    } catch (_: java.io.IOException) {
        return TextPreview.Unreadable
    }
    if (bytes.take(BinarySampleBytes).any { it == 0.toByte() }) return TextPreview.Binary
    val truncated = total > bytes.size
    val utf8 = decodeUtf8(bytes, allowCutEnd = truncated)
    val text = utf8 ?: String(bytes, Charsets.ISO_8859_1)
    return TextPreview.Lines(splitLines(text), truncated, total, latin1 = utf8 == null)
}

/** The text of [bytes] when they are valid UTF-8; with [allowCutEnd], up to three trailing bytes of a cut character are ignored. */
private fun decodeUtf8(bytes: ByteArray, allowCutEnd: Boolean): String? {
    for (drop in 0..(if (allowCutEnd) 3 else 0)) {
        val end = bytes.size - drop
        if (end < 0) return null
        try {
            return Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, 0, end))
                .toString()
        } catch (_: CharacterCodingException) {
            // Try again one byte shorter: the limit may have cut a character in two.
        }
    }
    return null
}

/** The lines of [text], very long ones cut into pieces of [MaxLineChars]; an empty text has no line. A final line break adds no empty line. */
internal fun splitLines(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val lines = text.split("\r\n", "\n", "\r").let { if (it.last().isEmpty()) it.dropLast(1) else it }
    return lines.flatMap { line -> if (line.length <= MaxLineChars) listOf(line) else line.chunked(MaxLineChars) }
}
