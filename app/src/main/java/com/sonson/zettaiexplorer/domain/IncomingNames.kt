package com.sonson.zettaiexplorer.domain

/**
 * The path of a document of the system's storage provider, from its id: "primary:Download/a.cbz" lies on the internal storage
 * ([primaryDir]), "1234-ABCD:Photos/a.jpg" on a card or drive, "raw:/storage/emulated/0/Download/a.cbz" is a path already. Null for
 * anything else (a root with nothing after it, a step that climbs out with "..").
 */
fun documentIdToPath(documentId: String, primaryDir: String): String? {
    val colon = documentId.indexOf(':')
    if (colon <= 0) return null
    val volume = documentId.substring(0, colon)
    val rest = documentId.substring(colon + 1)
    if (volume == "raw") return rest.takeIf { it.startsWith("/") && isInsideStorage(it) }
    if (rest.isEmpty() || rest.split('/').any { it == ".." || it == "." }) return null
    val root = if (volume == "primary") primaryDir else "/storage/$volume"
    return "$root/${rest.trimStart('/')}"
}

/** Whether [path] lies in a mounted shared storage (the internal one, or a card or drive): the only places a link may point the viewers at. */
fun isInsideStorage(path: String): Boolean {
    if (path.split('/').any { it == ".." }) return false
    return path.startsWith("/storage/") || path.startsWith("/sdcard/")
}

/**
 * A file name that is safe to create in the app's cache from what another app calls it: no folder, no control character, no leading dot
 * (hidden), at most 120 bytes of name and the extension kept. [mime] gives an extension to a name that has none.
 */
fun safeIncomingName(name: String?, mime: String?): String {
    var clean = (name ?: "").substringAfterLast('/').substringAfterLast('\\')
        .filter { it >= ' ' && it != '\u007f' }
        .trim()
        .trimStart('.')
    if (clean.isEmpty()) clean = "file"
    val extension = clean.substringAfterLast('.', "")
    if (extension.isEmpty()) mimeExtension(mime)?.let { clean = "$clean.$it" }
    if (clean.toByteArray().size > 120) {
        val ext = clean.substringAfterLast('.', "").let { if (it.isEmpty() || it.length > 10) "" else ".$it" }
        val stem = clean.removeSuffix(ext)
        var cut = stem
        while ((cut + ext).toByteArray().size > 120) cut = cut.dropLast(1)
        clean = cut + ext
    }
    return clean
}

private fun mimeExtension(mime: String?): String? = when (mime?.lowercase()) {
    "application/pdf" -> "pdf"
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/webp" -> "webp"
    "image/gif" -> "gif"
    "text/markdown", "text/x-markdown" -> "md"
    "application/vnd.comicbook+zip", "application/x-cbz" -> "cbz"
    "application/zip", "application/x-zip-compressed" -> "zip"
    "application/x-7z-compressed" -> "7z"
    else -> null
}
