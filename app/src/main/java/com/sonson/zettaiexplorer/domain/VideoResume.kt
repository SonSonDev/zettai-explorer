package com.sonson.zettaiexplorer.domain

/** Only a video at least this long is worth resuming; a clip is watched again from its start. */
const val ResumeMinDurationMs = 120_000L

/** Left before this, a video starts over (nothing was really watched). */
const val ResumeMinPositionMs = 10_000L

/** Left at or after this share of its length, a video counts as watched and starts over next time. */
const val ResumeDoneFraction = 0.95

/** How far before the place it was left a video restarts, to catch the sentence that was cut. */
const val ResumeBackMs = 3_000L

/** How many videos are remembered, the newest first. */
const val MaxResumes = 50

/** Where a video left at [positionMs] of [durationMs] should be remembered, or null when it should be forgotten (short, barely started or finished). */
fun resumePointFor(positionMs: Long, durationMs: Long): Long? =
    if (durationMs < ResumeMinDurationMs || positionMs < ResumeMinPositionMs || positionMs >= durationMs * ResumeDoneFraction) null else positionMs

/** Where a video remembered at [pointMs] restarts. */
fun resumeStartMs(pointMs: Long): Long = (pointMs - ResumeBackMs).coerceAtLeast(0L)

/** The remembered videos as stored: one `milliseconds<TAB>path` line each, newest first. */
fun decodeResumes(stored: String?): List<Pair<String, Long>> = stored.orEmpty().lineSequence().mapNotNull { line ->
    val tab = line.indexOf('\t')
    val ms = if (tab > 0) line.substring(0, tab).toLongOrNull() else null
    if (ms == null || tab == line.lastIndex) null else line.substring(tab + 1) to ms
}.toList()

fun encodeResumes(resumes: List<Pair<String, Long>>): String = resumes.joinToString("\n") { (path, ms) -> "$ms\t$path" }

/** [resumes] with [path] now at [pointMs] in front (a null point takes it out); the oldest beyond [MaxResumes] go. A path with a line break is never kept. */
fun withResume(resumes: List<Pair<String, Long>>, path: String, pointMs: Long?): List<Pair<String, Long>> {
    val others = resumes.filter { it.first != path }
    if (pointMs == null || '\n' in path) return others
    return (listOf(path to pointMs) + others).take(MaxResumes)
}
