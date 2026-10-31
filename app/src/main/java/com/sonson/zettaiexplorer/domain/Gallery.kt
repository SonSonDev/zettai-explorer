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
    /** Width over height as shown, from [displayAspect]. */
    val aspectRatio: Float = 1f,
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
 * ([exclusions] are whole paths), inside the folders the Gallery reads ([scope]) and still exist on disk ([exists]: the index can lag behind a
 * move or a delete).
 */
fun galleryEntries(
    media: List<IndexedMedia>,
    filter: GalleryFilter,
    exclusions: Set<String>,
    scope: FolderScope = FolderScope.Unrestricted,
    exists: (String) -> Boolean,
): List<FileEntry> = media
    .asSequence()
    .filter { filter.matches(it.type) && !inHiddenPath(it.path) && !isExcluded(File(it.path), exclusions) && scope.allows(it.path) && exists(it.path) }
    .distinctBy { it.path }
    .sortedWith(compareByDescending<IndexedMedia> { it.takenMillis }.thenBy { it.name.lowercase() }.thenBy { it.path })
    .map {
        FileEntry(
            path = it.path, name = it.name, type = it.type, sizeBytes = it.sizeBytes, modifiedMillis = it.takenMillis,
            aspectRatio = it.aspectRatio,
        )
    }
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

/** How the Gallery lays its media out: one list by date, the folders that hold them, or the user's groups of folders. */
enum class GalleryView { Timeline, Folders, Collections }

/** A folder that holds media, as an album: its newest item is the [cover]; [count] only counts the files directly inside it. */
data class GalleryFolder(val path: String, val name: String, val parentName: String, val count: Int, val cover: FileEntry)

/** The folder a media path lies in; MediaStore paths always use "/". */
fun folderOf(path: String): String = path.substringBeforeLast('/', missingDelimiterValue = "")

/** The folders holding [entries] (sub-folders are albums of their own), the one with the newest media first, then by name. */
fun galleryFolders(entries: List<FileEntry>): List<GalleryFolder> = entries
    .groupBy { folderOf(it.path) }
    .map { (path, items) ->
        val cover = items.maxWith(compareBy<FileEntry> { it.modifiedMillis }.thenByDescending { it.path })
        val parent = folderOf(path)
        GalleryFolder(
            path = path,
            name = path.substringAfterLast('/'),
            parentName = parent.substringAfterLast('/'),
            count = items.size,
            cover = cover,
        )
    }
    .sortedWith(compareByDescending<GalleryFolder> { it.cover.modifiedMillis }.thenBy { it.name.lowercase() }.thenBy { it.path })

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
