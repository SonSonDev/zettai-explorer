package com.sonson.zettaiexplorer.data.archive

import java.io.File

/** The format that reads [file], by its extension, or null when no format here can. */
fun archiveFormatOf(file: File): ArchiveFormat? = when (file.extension.lowercase()) {
    "zip" -> ZipFormat
    else -> null
}
