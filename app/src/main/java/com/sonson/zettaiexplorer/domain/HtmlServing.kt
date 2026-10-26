package com.sonson.zettaiexplorer.domain

import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * The file a page asked for, when it lies inside [folder]: [requestPath] (the part of the address after the page's prefix, already decoded) is
 * resolved against the folder, and anything that ends up outside it is refused. The check is on the canonical paths, so "..", a name made of
 * separators and a symbolic link pointing out of the folder all fail it. Null when the file is missing, is a folder or lies elsewhere.
 */
fun servedFile(folder: File, requestPath: String): File? {
    val base = try {
        folder.canonicalFile
    } catch (_: IOException) {
        return null
    }
    val candidate = try {
        File(base, requestPath.trimStart('/')).canonicalFile
    } catch (_: IOException) {
        return null
    }
    val inside = candidate.path.startsWith(base.path.trimEnd(File.separatorChar) + File.separator)
    return if (inside && candidate.isFile) candidate else null
}

private val mimeTypes = mapOf(
    "html" to "text/html", "htm" to "text/html", "css" to "text/css", "js" to "text/javascript", "mjs" to "text/javascript",
    "json" to "application/json", "map" to "application/json", "txt" to "text/plain", "csv" to "text/csv", "xml" to "text/xml",
    "svg" to "image/svg+xml", "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "gif" to "image/gif", "webp" to "image/webp",
    "avif" to "image/avif", "ico" to "image/x-icon", "bmp" to "image/bmp",
    "woff" to "font/woff", "woff2" to "font/woff2", "ttf" to "font/ttf", "otf" to "font/otf",
    "mp4" to "video/mp4", "webm" to "video/webm", "mp3" to "audio/mpeg", "wav" to "audio/wav", "ogg" to "audio/ogg",
    "pdf" to "application/pdf", "wasm" to "application/wasm",
)

/** The content type a page's resource is served with, by its extension; unknown ones are plain bytes. */
fun mimeTypeOfResource(name: String): String =
    mimeTypes[name.substringAfterLast('.', missingDelimiterValue = "").lowercase()] ?: "application/octet-stream"

/** Whether a served resource is text a browser reads with a character set (so it needs one when the file does not say). */
fun isTextResource(mimeType: String): Boolean = mimeType.startsWith("text/") || mimeType == "application/json" || mimeType == "image/svg+xml"

/**
 * Whether the first [length] bytes of [bytes] are well-formed UTF-8. A character cut by the end of the sample is not an error, so a prefix of a
 * larger file can be judged. Used to serve a page as UTF-8 when it is (the artifacts of Claude are, and have no `charset` of their own), and to
 * leave the choice to the page itself when it is not.
 */
fun looksUtf8(bytes: ByteArray, length: Int): Boolean {
    val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
    val result = decoder.decode(ByteBuffer.wrap(bytes, 0, length), java.nio.CharBuffer.allocate(length + 1), false)
    return !result.isError
}
