package com.sonson.zettaiexplorer.domain

/** A type shortcut of the explorer: lists every file of these types found anywhere under the storage root. */
enum class TypeFilter(val types: Set<FileType>) {
    Images(setOf(FileType.Image, FileType.Gif)),
    Videos(setOf(FileType.Video)),
    Pdf(setOf(FileType.Pdf)),
    Apk(setOf(FileType.Apk)),
    ;

    fun matches(type: FileType): Boolean = type in types
}
