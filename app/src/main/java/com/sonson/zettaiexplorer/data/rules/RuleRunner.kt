package com.sonson.zettaiexplorer.data.rules

import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.movable
import com.sonson.zettaiexplorer.domain.taggedPaths
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import java.io.File

/** What running a rule would move, shown before anything is touched. */
data class RulePreview(val rule: SortRule, val entries: List<FileEntry>, val destinationExists: Boolean)

/**
 * Finds what a [SortRule] would move now: it runs the saved search again (a walk, or the tag table when the query names
 * tags), so the answer is right after any change, then drops what is already in the destination and what lies in an excluded folder. Read-only: the move itself
 * goes through the explorer's paste.
 */
class RuleRunner(private val source: FileSource, private val tags: TagStore, private val exclusions: ExclusionStore) {
    /** [volumes] are the roots searched when the rule has no folder of its own. Hidden files are never moved by a rule. */
    suspend fun preview(rule: SortRule, volumes: List<File>): RulePreview {
        val query = SearchQuery.of(rule.query)
        val scopes = rule.scope?.let { listOf(File(it)) } ?: volumes
        val excluded = exclusionsFor(scopes, exclusions.paths.first())
        val found = if (query.isEmpty) {
            emptyList()
        } else if (query.hasTags) {
            val paths = taggedPaths(tags.tagsByPath.first(), query, scopes, showHidden = false, excluded = excluded)
            source.entriesOf(paths).filter { !it.missing && (rule.type == null || (!it.isDirectory && rule.type.matches(it.type))) }
        } else {
            source.scan(scopes, rule.type, showHidden = false, query = query, excluded = excluded).last().entries
        }
        val destination = File(rule.destination)
        return RulePreview(rule, movable(found, destination), destination.isDirectory)
    }
}
