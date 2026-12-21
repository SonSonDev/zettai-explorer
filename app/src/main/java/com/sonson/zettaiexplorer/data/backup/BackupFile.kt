package com.sonson.zettaiexplorer.data.backup

import kotlinx.serialization.Serializable

/** Version of the file layout below. A file with a higher number comes from a newer app and is refused, not guessed at. */
const val BackupVersion = 1

/** What the export file holds: the organisation data, exactly as stored (paths stay absolute). */
@Serializable
data class BackupFile(
    val version: Int,
    val exportedAt: Long,
    val favourites: List<BackupFavourite> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val rules: List<BackupRule> = emptyList(),
    /** Paths of the folders excluded from scans. Absent in files written before the exclusions existed. */
    val excluded: List<String> = emptyList(),
    /** The Gallery's collections, by name (their ids are not stable). Absent in files written before the collections existed. */
    val collections: List<BackupCollection> = emptyList(),
    /** Paths of the folders the audio player read, before every section had its own (they are the Music section's included folders). Read, no longer written. */
    val audioFolders: List<String> = emptyList(),
    /** The folders each section reads from or leaves out. Absent in files written before the sections had folders. */
    val sectionFolders: List<BackupSectionFolder> = emptyList(),
    /** Where each comic was left. Absent in files written before the comic library. */
    val comics: List<BackupComic> = emptyList(),
    /** The lines of the tidy page. Absent in files written before it. */
    val tidyRules: List<BackupTidyRule> = emptyList(),
    /** The comic collections, each by the names from the top level down to it (ids are not stable). Absent in older files. */
    val comicCollections: List<BackupComicCollection> = emptyList(),
)

@Serializable
data class BackupComicCollection(
    val path: List<String>,
    /** In the collection's order. */
    val comics: List<String> = emptyList(),
    /** Its place among its siblings when ordered by hand. Absent in older files (the automatic order). */
    val position: Int? = null,
    /** Whether [comics] is an order the user set by hand. */
    val comicsOrdered: Boolean = false,
)

@Serializable
data class BackupTidyRule(val extensions: List<String>, val source: String, val destination: String)

/** [section] is a `FolderSection` name. */
@Serializable
data class BackupSectionFolder(val section: String, val path: String, val included: Boolean)

@Serializable
data class BackupComic(val path: String, val page: Int, val pageCount: Int, val finished: Boolean, val readAt: Long)

@Serializable
data class BackupCollection(val name: String, val folders: List<String> = emptyList())

@Serializable
data class BackupFavourite(val path: String, val addedAt: Long)

@Serializable
data class BackupTag(val path: String, val name: String)

@Serializable
data class BackupRule(
    val name: String,
    val query: String,
    val type: String? = null,
    val scope: String? = null,
    val destination: String,
)

/** What an import did. A refused file changed nothing. */
sealed interface ImportResult {
    /**
     * [favourites], [tags], [rules], [excluded], [collections], [sectionFolders], [comics] and [tidyRules] count what was added; what the app already had is not counted. A
     * collection counts when it was created, not when folders were added to one that existed.
     */
    data class Done(val favourites: Int, val tags: Int, val rules: Int, val excluded: Int = 0, val collections: Int = 0, val sectionFolders: Int = 0, val comics: Int = 0, val tidyRules: Int = 0, val comicCollections: Int = 0) : ImportResult

    /** Not a file this app wrote (or damaged). */
    data object Invalid : ImportResult

    /** Written by a newer version of the app. */
    data object TooNew : ImportResult
}
