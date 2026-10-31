package com.sonson.zettaiexplorer.data.audio

import com.sonson.zettaiexplorer.domain.CoverEdit
import com.sonson.zettaiexplorer.domain.SongTags
import com.sonson.zettaiexplorer.domain.SongTagsPatch
import com.sonson.zettaiexplorer.domain.applyPatch

/** A song of the batch that could not be read or written, and why. */
data class BatchFailure(val path: String, val reason: SongTagFailure)

/**
 * What reading the songs of a batch gave. [songs] are the ones that can be edited, with the tags they hold; [unreadable] could not be read
 * (a format that is not editable, a damaged or missing file) and take no part in the batch. [cover] is the picture all editable songs
 * share, null when none has one or when [coverMixed] says they differ.
 */
class BatchLoad(
    val songs: Map<String, SongTags>,
    val unreadable: List<BatchFailure>,
    val cover: ByteArray?,
    val coverMixed: Boolean,
)

/**
 * What a batch did: the songs now holding the new tags, those that failed (each left exactly as it was), and whether [stopped] cut it short
 * (the songs not reached are in neither list).
 */
class BatchReport(val saved: List<String>, val failures: List<BatchFailure>, val stopped: Boolean)

/**
 * Edits the same fields of several songs: reads them all, then saves one song at a time through [SongTagUpdater], so each song is either
 * entirely changed or left as it was, and one that fails does not stop the others.
 */
class SongTagBatch(private val updater: SongTagUpdater) {
    suspend fun load(paths: List<String>, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): BatchLoad {
        val songs = LinkedHashMap<String, SongTags>()
        val unreadable = ArrayList<BatchFailure>()
        var cover: ByteArray? = null
        var coverSeen = false
        var coverMixed = false
        paths.forEachIndexed { index, path ->
            onProgress(index, paths.size)
            when (val read = updater.load(path)) {
                is SongTagRead.Failed -> unreadable += BatchFailure(path, read.reason)
                is SongTagRead.Read -> {
                    songs[path] = read.tags
                    // Only the first picture is kept in memory; the others are compared with it and dropped.
                    if (!coverSeen) {
                        cover = read.cover
                        coverSeen = true
                    } else if (!sameCover(cover, read.cover)) {
                        coverMixed = true
                    }
                }
            }
        }
        onProgress(paths.size, paths.size)
        return BatchLoad(songs, unreadable, cover.takeUnless { coverMixed }, coverMixed)
    }

    private fun sameCover(a: ByteArray?, b: ByteArray?): Boolean = if (a == null || b == null) a == null && b == null else a.contentEquals(b)

    /**
     * Applies [patch] and [cover] to every song of [songs]. [stop] is looked at between two songs: a song being written is always finished.
     * [onProgress] is told how many songs are done and which one is next.
     */
    suspend fun apply(
        songs: Map<String, SongTags>,
        patch: SongTagsPatch,
        cover: CoverEdit,
        stop: () -> Boolean = { false },
        onProgress: (done: Int, total: Int, path: String) -> Unit = { _, _, _ -> },
    ): BatchReport {
        val saved = ArrayList<String>()
        val failures = ArrayList<BatchFailure>()
        var stopped = false
        for ((index, entry) in songs.entries.withIndex()) {
            if (stop()) {
                stopped = true
                break
            }
            val (path, before) = entry
            onProgress(index, songs.size, path)
            when (val result = updater.save(path, before, applyPatch(before, patch), cover)) {
                SongTagSave.Saved -> saved += path
                is SongTagSave.Failed -> failures += BatchFailure(path, result.reason)
            }
        }
        onProgress(saved.size + failures.size, songs.size, "")
        return BatchReport(saved, failures, stopped)
    }
}
