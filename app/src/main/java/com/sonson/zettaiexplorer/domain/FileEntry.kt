package com.sonson.zettaiexplorer.domain

/** Coarse kind of a file, used for icons, sorting and (later) choosing a viewer. */
enum class FileType { Folder, Image, Gif, Video, Audio, Pdf, Apk, Html, Markdown, Text, Archive, Comic, Other }

data class FileEntry(
    val path: String,
    val name: String,
    val type: FileType,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    /** A favourite whose file is gone (deleted elsewhere, card removed): shown greyed, never opened. */
    val missing: Boolean = false,
    /** Width over height as shown (the Gallery's mosaic and masonry use it); 1 when unknown. */
    val aspectRatio: Float = 1f,
) {
    val isDirectory: Boolean get() = type == FileType.Folder
}

private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "avif", "bmp")
private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "3gp", "avi", "m4v")
/** Plain text the app shows itself (see the text viewer): notes, logs, data and configuration files, source code. */
private val textExtensions = setOf(
    "txt", "log", "json", "xml", "csv", "tsv", "yaml", "yml", "toml", "ini", "conf", "cfg", "properties", "srt", "vtt", "nfo",
    "sql", "sh", "bat", "diff", "patch", "gradle", "kt", "kts", "java", "py", "js", "ts", "css", "c", "h", "cpp", "rs", "go", "tex",
)
private val audioExtensions = setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "oga", "opus", "wma", "amr", "mid", "midi")

fun fileTypeOf(name: String, isDirectory: Boolean): FileType {
    if (isDirectory) return FileType.Folder
    return when (name.substringAfterLast('.', missingDelimiterValue = "").lowercase()) {
        in imageExtensions -> FileType.Image
        "gif" -> FileType.Gif
        in videoExtensions -> FileType.Video
        in audioExtensions -> FileType.Audio
        "pdf" -> FileType.Pdf
        "apk" -> FileType.Apk
        "html", "htm" -> FileType.Html
        "md", "markdown" -> FileType.Markdown
        in textExtensions -> FileType.Text
        "cbz" -> FileType.Comic
        in archiveExtensions -> FileType.Archive
        else -> FileType.Other
    }
}
