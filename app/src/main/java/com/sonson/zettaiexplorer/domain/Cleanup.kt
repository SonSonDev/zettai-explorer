package com.sonson.zettaiexplorer.domain

import java.io.File

/** The three lists of the storage clean-up page. */
enum class CleanupKind { Large, Apk, Screenshots }

/** The sizes the "large files" chip offers, in MB (decimal, as the system's file sizes are shown). */
val LargeFileChoicesMb = listOf(50, 100, 500, 1000)

const val DefaultLargeFileMb = 100

/** The size above which a file is a "large file". */
fun largeFileBytes(megabytes: Int): Long = megabytes * 1_000_000L

/** A picture counts as a screenshot when the folder directly holding it is called "Screenshots" or "Screenshot", whatever the case. */
fun isScreenshotFile(file: File): Boolean = file.parentFile?.name?.lowercase() in setOf("screenshots", "screenshot")

/**
 * The order of a clean-up list: the biggest large files first, the oldest APKs and screenshots first (what is most likely
 * forgotten comes first; ties by name so the order is stable).
 */
fun List<FileEntry>.sortedForCleanup(kind: CleanupKind): List<FileEntry> = when (kind) {
    CleanupKind.Large -> sortedWith(compareByDescending<FileEntry> { it.sizeBytes }.thenBy { it.path })
    CleanupKind.Apk, CleanupKind.Screenshots -> sortedWith(compareBy<FileEntry> { it.modifiedMillis }.thenBy { it.path })
}
