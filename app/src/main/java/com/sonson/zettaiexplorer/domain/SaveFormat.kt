package com.sonson.zettaiexplorer.domain

/** The formats the editor can write: the platform encodes these three. */
enum class SaveFormat(val extension: String) {
    Jpeg("jpg"),
    Png("png"),
    Webp("webp"),
}

/** The format an edited copy of [name] is written in: PNG and WebP stay as they are, everything else (JPEG, HEIC, AVIF, BMP) becomes JPEG. */
fun saveFormatFor(name: String): SaveFormat = when (name.substringAfterLast('.', "").lowercase()) {
    "png" -> SaveFormat.Png
    "webp" -> SaveFormat.Webp
    else -> SaveFormat.Jpeg
}

/**
 * The file name of an edited copy of [original]: the same name when the format stays (the clash rule then adds " (1)"), or the
 * name with the new extension when the format changed ("photo.heic" becomes "photo.jpg"). A JPEG keeps ".jpeg" if it had it.
 */
fun editedFileName(original: String, format: SaveFormat): String {
    val dot = original.lastIndexOf('.')
    val base = if (dot > 0) original.substring(0, dot) else original
    val current = if (dot > 0) original.substring(dot + 1) else ""
    val keeps = current.lowercase() in format.extensions
    return if (keeps) original else "$base.${format.extension}"
}

/** Every extension a file written in this format may already carry. */
private val SaveFormat.extensions: Set<String>
    get() = when (this) {
        SaveFormat.Jpeg -> setOf("jpg", "jpeg")
        SaveFormat.Png -> setOf("png")
        SaveFormat.Webp -> setOf("webp")
    }
