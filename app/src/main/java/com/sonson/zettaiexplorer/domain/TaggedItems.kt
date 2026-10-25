package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * The tagged paths a tag search lists: under one of [scopes], carrying every tag of [query], with a name matching its words,
 * not hidden (no dot-prefixed step below the scope, unless [showHidden]) and not inside an excluded folder. Whether a path still exists is the caller's
 * business. Pure, so the rule is tested without a database.
 */
fun taggedPaths(
    tagsByPath: Map<String, List<String>>,
    query: SearchQuery,
    scopes: List<File>,
    showHidden: Boolean,
    /** Full paths of excluded folders that apply (see [exclusionsFor]); what lies inside them is left out. */
    excluded: Set<String> = emptySet(),
): List<String> = tagsByPath.entries
    .filter { (path, tags) ->
        val file = File(path)
        !isExcluded(file, excluded) && query.tagsMatch(tags) && query.matchesName(file.name) && scopes.any { scope ->
            file.startsWith(scope) && file != scope &&
                (showHidden || file.relativeTo(scope).path.split(File.separatorChar).none { it.startsWith('.') })
        }
    }
    .map { it.key }
