package com.sonson.zettaiexplorer.domain

/** A type shortcut of the explorer: lists every file of these types found anywhere under the storage root. */
enum class TypeFilter(val types: Set<FileType>) {
    Images(setOf(FileType.Image, FileType.Gif)),
    Videos(setOf(FileType.Video)),
    Audio(setOf(FileType.Audio)),
    Pdf(setOf(FileType.Pdf)),
    Html(setOf(FileType.Html)),
    Apk(setOf(FileType.Apk)),
    ;

    fun matches(type: FileType): Boolean = type in types
}
