package com.sonson.zettaiexplorer.data.archive

import java.io.File

/**
 * The format that reads [file], by its name, or null when no format here can. A gz, bz2 or xz holding a tar ("a.tar.gz") is read as a tar,
 * as are tgz, tbz2 and txz; any other gz, bz2 or xz is a single compressed file. rar is not handled (it opens with another app).
 * `domain.archiveExtensions` lists the same extensions, for the file type.
 */
fun archiveFormatOf(file: File): ArchiveFormat? {
    val tar = file.name.lowercase().substringBeforeLast('.').endsWith(".tar")
    return when (file.extension.lowercase()) {
        "zip" -> ZipFormat
        "7z" -> SevenZipFormat
        "tar" -> TarFormat(WholeCompression.None)
        "tgz" -> TarFormat(WholeCompression.Gzip)
        "tbz2" -> TarFormat(WholeCompression.Bzip2)
        "txz" -> TarFormat(WholeCompression.Xz)
        "gz" -> if (tar) TarFormat(WholeCompression.Gzip) else SingleFileFormat(WholeCompression.Gzip)
        "bz2" -> if (tar) TarFormat(WholeCompression.Bzip2) else SingleFileFormat(WholeCompression.Bzip2)
        "xz" -> if (tar) TarFormat(WholeCompression.Xz) else SingleFileFormat(WholeCompression.Xz)
        else -> null
    }
}
