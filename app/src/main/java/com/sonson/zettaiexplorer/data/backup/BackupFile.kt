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
)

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
    /** [favourites], [tags], [rules] and [excluded] count what was added; what the app already had is not counted. */
    data class Done(val favourites: Int, val tags: Int, val rules: Int, val excluded: Int = 0) : ImportResult

    /** Not a file this app wrote (or damaged). */
    data object Invalid : ImportResult

    /** Written by a newer version of the app. */
    data object TooNew : ImportResult
}
