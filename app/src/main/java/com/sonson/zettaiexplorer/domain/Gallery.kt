package com.sonson.zettaiexplorer.domain

import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One photo, GIF or video as the media index reports it. [takenMillis] is the date taken, else the date modified. */
data class IndexedMedia(
    val path: String,
    val name: String,
    val type: FileType,
    val sizeBytes: Long,
    val takenMillis: Long,
)

/** Which media the Gallery shows. */
enum class GalleryFilter {
    All,
    Photos,
    Videos,
    ;

    fun matches(type: FileType): Boolean = when (this) {
        All -> true
        Photos -> type == FileType.Image || type == FileType.Gif
        Videos -> type == FileType.Video
    }
}

/** The media of one day, newest first. */
data class DayGroup(val day: LocalDate, val entries: List<FileEntry>)

/** Whether [path] is, or lies inside, a dot-prefixed file or folder (this covers the internal `.trash` of each volume). */
fun inHiddenPath(path: String): Boolean = path.split('/').any { it.length > 1 && it.startsWith('.') }

/**
 * What the Gallery lists, newest first: the indexed media that pass [filter], are not hidden, not inside an excluded folder
 * ([exclusions] are whole paths) and still exist on disk ([exists]: the index can lag behind a move or a delete).
 */
fun galleryEntries(
    media: List<IndexedMedia>,
    filter: GalleryFilter,
    exclusions: Set<String>,
    exists: (String) -> Boolean,
): List<FileEntry> = media
    .asSequence()
    .filter { filter.matches(it.type) && !inHiddenPath(it.path) && !isExcluded(File(it.path), exclusions) && exists(it.path) }
    .distinctBy { it.path }
    .sortedWith(compareByDescending<IndexedMedia> { it.takenMillis }.thenBy { it.name.lowercase() }.thenBy { it.path })
    .map { FileEntry(path = it.path, name = it.name, type = it.type, sizeBytes = it.sizeBytes, modifiedMillis = it.takenMillis) }
    .toList()

/** Narrows the Gallery to the starred items and/or to those carrying [tag] (same spelling rules as everywhere); the order is kept. */
fun refineGallery(
    entries: List<FileEntry>,
    favourites: Set<String>,
    tags: Map<String, List<String>>,
    favouritesOnly: Boolean,
    tag: String?,
): List<FileEntry> = entries.filter { entry ->
    (!favouritesOnly || entry.path in favourites) && (tag == null || tags[entry.path].orEmpty().any { sameTag(it, tag) })
}

/** Groups [entries], already newest first, under the calendar day they fall on in [zone]; the order is kept. */
fun groupByDay(entries: List<FileEntry>, zone: ZoneId): List<DayGroup> {
    val groups = ArrayList<DayGroup>()
    var currentDay: LocalDate? = null
    var current = ArrayList<FileEntry>()
    for (entry in entries) {
        val day = Instant.ofEpochMilli(entry.modifiedMillis).atZone(zone).toLocalDate()
        if (day != currentDay) {
            if (currentDay != null) groups += DayGroup(currentDay, current)
            currentDay = day
            current = ArrayList()
        }
        current += entry
    }
    if (currentDay != null) groups += DayGroup(currentDay, current)
    return groups
}
