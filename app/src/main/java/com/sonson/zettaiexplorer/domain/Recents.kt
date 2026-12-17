package com.sonson.zettaiexplorer.domain

import java.time.Instant
import java.time.ZoneId

/** How many opened files are remembered. */
const val MaxRecents = 200

/** A file opened in a viewer, with the moment (epoch milliseconds). */
data class RecentFile(val path: String, val openedAt: Long)

/** The headings of the Recents page: the day of opening, then the week, then the rest. */
enum class RecentDay { Today, Yesterday, ThisWeek, Earlier }

/** Which heading [openedAt] falls under, the days counted in [zone] (a week is the last 7 days, today included). */
fun recentDay(openedAt: Long, now: Long, zone: ZoneId): RecentDay {
    val day = Instant.ofEpochMilli(openedAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val ago = java.time.temporal.ChronoUnit.DAYS.between(day, today)
    return when {
        ago <= 0 -> RecentDay.Today // a clock set back puts the future with today
        ago == 1L -> RecentDay.Yesterday
        ago < 7 -> RecentDay.ThisWeek
        else -> RecentDay.Earlier
    }
}

/** The files under their headings, newest first, a heading with nothing under it left out. [keep] filters by type. */
fun groupRecents(files: List<RecentFile>, now: Long, zone: ZoneId, keep: (RecentFile) -> Boolean = { true }): List<Pair<RecentDay, List<RecentFile>>> =
    files.filter(keep).sortedByDescending { it.openedAt }.groupBy { recentDay(it.openedAt, now, zone) }
        .toList().sortedBy { it.first.ordinal }

/** The type filters of the Recents page. */
enum class RecentKind { All, Images, Videos, Pdf, Comics, Documents }

/** The file name's kind for the filter; null for a file the page does not list (a song, an unknown type, a folder). */
fun recentKindOf(path: String): RecentKind? = when (fileTypeOf(path.substringAfterLast('/'), false)) {
    FileType.Image, FileType.Gif -> RecentKind.Images
    FileType.Video -> RecentKind.Videos
    FileType.Pdf -> RecentKind.Pdf
    FileType.Comic -> RecentKind.Comics
    FileType.Html, FileType.Markdown, FileType.Text, FileType.Archive -> RecentKind.Documents
    else -> null
}

/** Whether a file with this path is noted when opened: only a type one of the viewers shows. */
fun isRecordable(path: String): Boolean = recentKindOf(path) != null

/** Whether [path] matches [kind]. */
fun matchesKind(path: String, kind: RecentKind): Boolean = kind == RecentKind.All || recentKindOf(path) == kind

