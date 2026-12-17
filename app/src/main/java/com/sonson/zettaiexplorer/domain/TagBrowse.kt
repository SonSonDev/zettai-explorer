package com.sonson.zettaiexplorer.domain

/**
 * What the Tags page shows for the tags [picked]: the items that carry all of them ([paths], by file name) and, for every tag those items
 * carry, how many of them do ([counts]: what would be left if that tag were picked too; for a picked tag, all of [paths]).
 * With nothing picked there is no result list, only the use of every tag.
 */
data class TagBrowse(val paths: List<String>, val counts: Map<String, Int>)

fun browseTags(byPath: Map<String, List<String>>, picked: Set<String>): TagBrowse {
    val matching = if (picked.isEmpty()) byPath else byPath.filterValues { tags -> picked.all { it in tags } }
    val counts = tagUsage(matching.values)
    val paths = if (picked.isEmpty()) emptyList() else matching.keys.sortedWith(compareBy({ it.substringAfterLast('/').lowercase() }, { it }))
    return TagBrowse(paths, counts)
}
